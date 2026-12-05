package nightguard.core;

import java.time.*;

/**
 * Representa um intervalo temporário de descanso criado pela tela "Dormir por".
 *
 * <p>{@code shutdownAt} indica quando solicitar o desligamento e {@code releaseAt} quando termina
 * a proteção temporária. O plano separado não altera a rotina diária.
 */
public record SleepPlan(Instant shutdownAt, Instant releaseAt) {
  /** Rejeita planos incompletos ou com liberação anterior ao desligamento. */
  public SleepPlan {
    if (shutdownAt == null || releaseAt == null || !releaseAt.isAfter(shutdownAt))
      throw new IllegalArgumentException("O período de descanso deve terminar após o desligamento.");
  }

  /** Informa se o instante está dentro do intervalo de bloqueio temporário. */
  public boolean isBlocking(Instant now) {
    return !now.isBefore(shutdownAt) && now.isBefore(releaseAt);
  }

  /** Informa se o plano temporário já chegou ao seu horário de liberação. */
  public boolean isExpired(Instant now) {
    return !now.isBefore(releaseAt);
  }
}
