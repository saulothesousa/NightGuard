package nightguard;

import nightguard.config.*;
import nightguard.core.*;

/** Ponto de entrada que direciona os comandos da interface e os serviços acionados pelo systemd. */
public final class Main {
  /** Interpreta o comando recebido e inicia a operação correspondente do NightGuard. */
  public static void main(String[] args) {
    try {
      SettingsManager manager = new SettingsManager();
      String command = args.length == 0 ? "--ui" : args[0];
      switch (command) {
        case "--tick", "--scheduled" ->
            new GuardService(manager, new ShutdownManager(CommandRunner.system()))
                .tick(command.equals("--scheduled"));
        case "--warn" ->
            new GuardService(manager, new ShutdownManager(CommandRunner.system()))
                .warn(Integer.parseInt(args[1]));
        case "--sleep" ->
            new GuardService(manager, new ShutdownManager(CommandRunner.system())).sleepTick();
        case "--status" -> {
          Settings s = manager.load();
          System.out.println(
              "Proteção: "
                  + s.enabled()
                  + " | desligamento real autorizado: "
                  + s.realShutdown()
                  + " | "
                  + s.shutdown()
                  + " → "
                  + s.release());
        }
        case "--init" -> {
          if (!java.nio.file.Files.exists(manager.dir().resolve("settings.properties")))
            manager.save(Settings.defaults());
        }
        case "--authorize" -> {
          try (var lock = manager.lock("engine")) {
            if (lock == null) throw new IllegalStateException("Agendador ocupado");
            manager.save(manager.load().withAuthorization(true));
          }
          System.out.println("Desligamento autorizado; proteção permanece no estado anterior.");
        }
        case "--disable" ->
            new ConfigurationService(manager, new ScheduleManager())
                .save(manager.load().withEnabled(false));
        case "--sync" ->
            new ConfigurationService(manager, new ScheduleManager()).save(manager.load());
        case "--ui", "--background", "--smoke" -> nightguard.ui.MainWindow.launchUi(args);
        default -> throw new IllegalArgumentException("Opção desconhecida: " + command);
      }
    } catch (Exception e) {
      System.err.println("NightGuard: " + e.getMessage());
      e.printStackTrace();
      System.exit(1);
    }
  }
}
