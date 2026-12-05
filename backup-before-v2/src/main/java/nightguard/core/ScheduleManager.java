package nightguard.core;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import nightguard.config.*;

/** Cria, ativa e desativa temporizadores de usuário do systemd para a rotina diária. */
public final class ScheduleManager {
  public static final List<String> TIMERS =
      List.of(
          "nightguard-shutdown.timer",
          "nightguard-warning-1200.timer",
          "nightguard-warning-600.timer",
          "nightguard-warning-300.timer",
          "nightguard-warning-30.timer",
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
}
