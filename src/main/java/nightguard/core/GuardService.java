package nightguard.core;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import nightguard.config.*;

/** Coordena a leitura do estado, a execução do motor e os avisos do serviço em segundo plano. */
public final class GuardService {
  private final SettingsManager manager;
  private final ShutdownManager shutdown;

  /** Recebe os gerenciadores de configuração e de desligamento usados pelo serviço. */
  public GuardService(SettingsManager manager, ShutdownManager shutdown) {
    this.manager = manager;
    this.shutdown = shutdown;
  }

  /** Lê propriedades de um arquivo existente ou retorna um conjunto vazio quando não existe. */
  public static Properties read(Path path) throws IOException {
    Properties p = new Properties();
    if (Files.exists(path))
      try (var in = Files.newInputStream(path)) {
        p.load(in);
      }
    return p;
  }

  /** Atualiza o estado da proteção e solicita o desligamento se a decisão assim indicar. */
  public void tick(boolean scheduled) throws IOException {
    try (var lock = manager.lock("engine")) {
      if (lock == null) return;
      Settings s = manager.load();
      if (handleSleepPlan(s)) return;
      Path path = manager.dir().resolve("runtime.properties");
      Properties old = read(path);
      String boot = Files.readString(Path.of("/proc/sys/kernel/random/boot_id")).trim();
      var result = new GuardEngine().evaluate(s, ZonedDateTime.now(), old, boot, scheduled);
      SettingsManager.store(path, result.state());
      if (result.remaining() > 0
          && !old.getProperty("interval", "").equals(result.state().getProperty("interval", "")))
        notice(
            "boot",
            Instant.now().plusSeconds(result.remaining()),
            "Computador no período de descanso");
      if (result.shutdown()) {
        System.out.println("NightGuard: solicitando desligamento pelo logind");
        shutdown.shutdown(manager.load(), false);
      }
    }
  }

  /** Processa exclusivamente o plano temporário acionado por seu temporizador único. */
  public void sleepTick() throws IOException {
    try (var lock = manager.lock("engine")) {
      if (lock == null) return;
      Settings settings = manager.load();
      if (!handleSleepPlan(settings))
        System.out.println("NightGuard: o plano temporário já foi cancelado ou terminou.");
    }
  }

  /**
   * Aplica um plano temporário vigente antes da rotina diária.
   *
   * @return indica se havia um plano temporário que foi processado
   */
  private boolean handleSleepPlan(Settings settings) throws IOException {
    SleepPlanManager plans = new SleepPlanManager(manager);
    Optional<SleepPlan> optional = plans.load();
    if (optional.isEmpty()) return false;
    SleepPlan plan = optional.get();
    Instant now = Instant.now();
    if (plan.isExpired(now)) {
      plans.clear();
      new ScheduleManager().cancelSleepPlan();
      return false;
    }
    if (plan.isBlocking(now)) {
      notice("sleep", plan.releaseAt(), "Descanso temporário ativo até " + plan.releaseAt());
      shutdown.shutdownTemporary(settings, false);
      return true;
    }
    return false;
  }

  /** Calcula e publica o aviso se o desligamento estiver próximo do intervalo solicitado. */
  public void warn(int seconds) throws IOException {
    try (var lock = manager.lock("engine")) {
      if (lock == null) return;
      Settings s = manager.load();
      if (!s.enabled() || !s.realShutdown() || !s.warnings()) return;
      ZonedDateTime now = ZonedDateTime.now();
      ZonedDateTime next = new TimeMonitor(s).nextShutdown(now);
      long delta = Duration.between(now, next).getSeconds();
      if (delta < 0 || delta > seconds + 5 || delta < seconds - 15) return;
      notice(
          "warning",
          next.toInstant(),
          "Desligamento em " + (seconds >= 60 ? seconds / 60 + " minutos" : seconds + " segundos"));
    }
  }

  /** Persiste o aviso e tenta mostrá-lo na interface gráfica e no serviço de notificações. */
  private void notice(String type, Instant deadline, String text) throws IOException {
    Properties p = new Properties();
    p.setProperty("id", UUID.randomUUID().toString());
    p.setProperty("type", type);
    p.setProperty("deadline", deadline.toString());
    p.setProperty("message", text);
    SettingsManager.store(manager.dir().resolve("notice.properties"), p);
    // A janela pode estar completamente fechada. Reabra apenas o receptor de avisos.
    try {
      CommandRunner.system()
          .run(List.of("systemctl", "--user", "--quiet", "is-active", "graphical-session.target"));
      CommandRunner.system().run(List.of("systemctl", "--user", "start", "nightguard-ui.service"));
    } catch (IOException unavailable) {
      System.err.println("Receptor gráfico indisponível: " + unavailable.getMessage());
    }
    try {
      CommandRunner.system()
          .run(
              List.of(
                  "notify-send",
                  "--app-name=NightGuard",
                  "--urgency=critical",
                  "--expire-time=20000",
                  "NightGuard",
                  text + ". Salve seus arquivos."));
    } catch (IOException e) {
      System.err.println("Notificação KDE indisponível: " + e.getMessage());
    }
  }
}
