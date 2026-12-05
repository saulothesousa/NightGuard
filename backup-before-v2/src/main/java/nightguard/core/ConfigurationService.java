package nightguard.core;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import nightguard.config.*;

/** Salva a rotina diária de forma transacional e segura junto aos temporizadores do systemd. */
public final class ConfigurationService {
  private final SettingsManager manager;
  private final ScheduleManager schedule;

  /** Recebe o gerenciador de configurações e o componente que controla os temporizadores. */
  public ConfigurationService(SettingsManager manager, ScheduleManager schedule) {
    this.manager = manager;
    this.schedule = schedule;
  }

  /** Desativa antes de atualizar os temporizadores e só reativa se todas as etapas funcionarem. */
  public void save(Settings settings) throws IOException {
    try (var lock = manager.lock("engine")) {
      if (lock == null) throw new IOException("Agendador ocupado. Tente novamente.");
      if (settings.enabled() && !schedule.installed())
        throw new IOException("Instale o aplicativo antes de ativar a proteção.");
      manager.save(settings.withEnabled(false));
      try {
        schedule.apply(settings);
        SettingsManager.store(manager.dir().resolve("runtime.properties"), new Properties());
        Files.deleteIfExists(manager.dir().resolve("notice.properties"));
        manager.save(settings);
      } catch (IOException e) {
        try {
          schedule.apply(settings.withEnabled(false));
        } catch (IOException cleanup) {
          e.addSuppressed(cleanup);
        }
        throw e;
      }
    }
  }
}
