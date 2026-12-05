package nightguard.core;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import nightguard.config.SettingsManager;

/** Persiste o plano temporário em arquivo separado das configurações da rotina diária. */
public final class SleepPlanManager {
  private static final String FILE = "sleep-plan.properties";
  private final SettingsManager settings;

  /** Recebe o gerenciador que define a pasta de persistência do plano. */
  public SleepPlanManager(SettingsManager settings) {
    this.settings = settings;
  }

  /** Carrega o plano agendado ou retorna vazio quando não há descanso temporário. */
  public Optional<SleepPlan> load() throws IOException {
    Path file = settings.dir().resolve(FILE);
    if (!Files.exists(file)) return Optional.empty();
    Properties values = GuardService.read(file);
    try {
      return Optional.of(
          new SleepPlan(
              Instant.parse(values.getProperty("shutdownAt")),
              Instant.parse(values.getProperty("releaseAt"))));
    } catch (RuntimeException invalid) {
      throw new IOException("Plano 'Dormir por' inválido.", invalid);
    }
  }

  /** Grava atomicamente o próximo intervalo de descanso temporário. */
  public void save(SleepPlan plan) throws IOException {
    Properties values = new Properties();
    values.setProperty("shutdownAt", plan.shutdownAt().toString());
    values.setProperty("releaseAt", plan.releaseAt().toString());
    SettingsManager.store(settings.dir().resolve(FILE), values);
  }

  /** Remove somente o plano temporário, preservando a rotina diária. */
  public void clear() throws IOException {
    Files.deleteIfExists(settings.dir().resolve(FILE));
  }
}
