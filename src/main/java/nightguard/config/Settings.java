package nightguard.config;

import java.time.LocalTime;

/** Representa as configurações imutáveis e validadas da rotina diária do NightGuard. */
public record Settings(
    LocalTime shutdown,
    LocalTime release,
    boolean enabled,
    int bootGraceSeconds,
    boolean warnings,
    boolean force,
    boolean realShutdown) {
  /** Valida horários, limites de espera e autorização antes de criar uma configuração. */
  public Settings {
    if (shutdown == null || release == null || shutdown.equals(release))
      throw new IllegalArgumentException("Desligamento e liberação devem ter horários diferentes.");
    if (shutdown.getSecond() != 0
        || release.getSecond() != 0
        || shutdown.getNano() != 0
        || release.getNano() != 0)
      throw new IllegalArgumentException("Use horários HH:mm, sem segundos.");
    if (bootGraceSeconds < 0 || bootGraceSeconds > 3600)
      throw new IllegalArgumentException("A espera deve estar entre 0 e 3600 segundos.");
    if (enabled && !realShutdown)
      throw new IllegalArgumentException("Autorize o desligamento real antes de ativar.");
  }

  /** Cria a rotina padrão, desativada, sem autorização para desligamento real. */
  public static Settings defaults() {
    return new Settings(LocalTime.of(3, 0), LocalTime.of(7, 0), false, 30, true, false, false);
  }

  /** Retorna uma cópia da configuração com a proteção ativada ou desativada. */
  public Settings withEnabled(boolean value) {
    return new Settings(shutdown, release, value, bootGraceSeconds, warnings, force, realShutdown);
  }

  /** Retorna uma cópia com a autorização atualizada e a proteção desativada se revogada. */
  public Settings withAuthorization(boolean value) {
    return new Settings(
        shutdown, release, value && enabled, bootGraceSeconds, warnings, force, value);
  }
}
