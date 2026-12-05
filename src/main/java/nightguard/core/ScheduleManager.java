package nightguard.core;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import nightguard.config.*;

/** Cria, ativa, desativa e cancela temporizadores de usuário do systemd. */
public final class ScheduleManager {
  public static final List<String> TIMERS =
      List.of(
          "nightguard-shutdown.timer",
          "nightguard-warning-1200.timer",
          "nightguard-warning-600.timer",
          "nightguard-warning-300.timer",
          "nightguard-warning-30.timer",
          "nightguard-sleep.timer",
          "nightguard-watch.timer");
  private final Path units;
  private final CommandRunner runner;

  /** Usa a pasta de unidades padrão ou configurada e o executor de comandos do sistema. */
  public ScheduleManager() {
    this(
        Path.of(
            System.getProperty(
                "nightguard.units", System.getProperty("user.home") + "/.config/systemd/user")),
        CommandRunner.system());
  }

  /** Recebe a pasta de unidades e o executor, possibilitando testes sem systemd real. */
  public ScheduleManager(Path units, CommandRunner runner) {
    this.units = units;
    this.runner = runner;
  }

  /** Verifica se a unidade de monitoramento foi instalada. */
  public boolean installed() {
    return Files.isRegularFile(units.resolve("nightguard-watch.service"));
  }

  /** Atualiza os horários diários e ativa ou desativa os temporizadores necessários. */
  public void apply(Settings s) throws IOException {
    if (!installed()) {
      if (s.enabled())
        throw new IOException(
            "Instale o NightGuard antes de ativar a proteção (scripts/install.sh).");
      return;
    }
    runner.run(command("stop", TIMERS));
    if (!s.enabled()) {
      runner.run(command("disable", TIMERS));
      return;
    }
    writeTimer("nightguard-shutdown", s.shutdown());
    for (int seconds : List.of(1200, 600, 300, 30))
      writeTimer("nightguard-warning-" + seconds, s.shutdown().minusSeconds(seconds));
    runner.run(List.of("systemctl", "--user", "daemon-reload"));
    List<String> enabled = new ArrayList<>();
    enabled.add("nightguard-shutdown.timer");
    enabled.add("nightguard-watch.timer");
    if (s.warnings())
      for (int i : List.of(1200, 600, 300, 30)) enabled.add("nightguard-warning-" + i + ".timer");
    runner.run(command("disable", TIMERS));
    runner.run(command("enable", enabled));
    runner.run(command("start", enabled));
  }

  /**
   * Instala um temporizador absoluto independente para o plano temporário "Dormir por".
   *
   * <p>O temporizador temporário é separado da rotina diária, portanto alterações e cancelamentos
   * não modificam os horários habituais. O monitoramento também é iniciado para cobrir reinícios
   * ocorridos durante o intervalo de descanso.
   */
  public void applySleepPlan(SleepPlan plan) throws IOException {
    if (!installed()) throw new IOException("Instale o NightGuard antes de programar um descanso.");
    writeAbsoluteTimer("nightguard-sleep", plan.shutdownAt());
    runner.run(List.of("systemctl", "--user", "daemon-reload"));
    runner.run(command("disable", List.of("nightguard-sleep.timer")));
    runner.run(command("enable", List.of("nightguard-sleep.timer", "nightguard-watch.timer")));
    runner.run(command("start", List.of("nightguard-sleep.timer", "nightguard-watch.timer")));
  }

  /** Interrompe e desativa somente o temporizador temporário de uso único. */
  /** Interrompe e desativa somente o temporizador de descanso temporário. */
  public void cancelSleepPlan() throws IOException {
    if (!installed()) return;
    runner.run(command("stop", List.of("nightguard-sleep.timer")));
    runner.run(command("disable", List.of("nightguard-sleep.timer")));
  }

  /** Monta a linha de comando systemctl para a ação e as unidades fornecidas. */
  private static List<String> command(String verb, List<String> names) {
    List<String> c = new ArrayList<>(List.of("systemctl", "--user", verb));
    c.addAll(names);
    return c;
  }

  /** Grava uma unidade de temporizador recorrente para o horário local informado. */
  private void writeTimer(String name, LocalTime time) throws IOException {
    Files.writeString(
        units.resolve(name + ".timer"),
        "[Unit]\nDescription=NightGuard daily schedule\n[Timer]\nOnCalendar=*-*-* "
            + String.format("%02d:%02d:%02d", time.getHour(), time.getMinute(), time.getSecond())
            + "\n"
            + "AccuracySec=1s\n"
            + "RandomizedDelaySec=0\n"
            + "Persistent=false\n"
            + "[Install]\n"
            + "WantedBy=timers.target\n");
  }

  /** Grava uma expressão de calendário systemd para um instante local único e absoluto. */
  private void writeAbsoluteTimer(String name, Instant instant) throws IOException {
    ZonedDateTime local = instant.atZone(ZoneId.systemDefault());
    String when = local.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    Files.writeString(
        units.resolve(name + ".timer"),
        "[Unit]\nDescription=NightGuard one-off sleep schedule\n[Timer]\nOnCalendar="
            + when
            + "\nAccuracySec=1s\nPersistent=true\n[Install]\nWantedBy=timers.target\n");
  }
}
