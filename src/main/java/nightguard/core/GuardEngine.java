package nightguard.core;

import java.time.*;
import java.util.*;
import nightguard.config.*;

/** Avalia, sem efeitos colaterais, se o período configurado deve solicitar desligamento. */
public final class GuardEngine {
  /** Reúne o novo estado persistível, a decisão de desligar e o tempo restante de espera. */
  public record Decision(Properties state, boolean shutdown, long remaining) {}

  /** Calcula a decisão de proteção para o instante, inicialização e estado previamente salvos. */
  public Decision evaluate(
      Settings s, ZonedDateTime now, Properties old, String bootId, boolean scheduled) {
    Properties state = new Properties();
    state.putAll(old);
    TimeMonitor monitor = new TimeMonitor(s);
    if (!s.enabled() || !s.realShutdown()) return new Decision(new Properties(), false, -1);
    if (!monitor.contains(now.toLocalTime())) {
      Properties free = new Properties();
      free.setProperty("lastFree", now.toInstant().toString());
      free.setProperty("freeBoot", bootId);
      return new Decision(free, false, -1);
    }
    if (bootId.equals(old.getProperty("freeBoot"))) {
      long elapsed =
          Duration.between(Instant.parse(old.getProperty("lastFree")), now.toInstant())
              .getSeconds();
      if (elapsed >= 0 && elapsed <= 15) scheduled = true;
    }
    String interval = bootId + "/" + monitor.intervalKey(now);
    if (!interval.equals(state.getProperty("interval"))) {
      state.clear();
      state.setProperty("interval", interval);
      state.setProperty(
          "deadline", now.toInstant().plusSeconds(scheduled ? 0 : s.bootGraceSeconds()).toString());
    }
    if (scheduled) state.setProperty("deadline", now.toInstant().toString());
    long remaining =
        Duration.between(now.toInstant(), Instant.parse(state.getProperty("deadline")))
            .getSeconds();
    Instant retry = Instant.parse(state.getProperty("retryAfter", Instant.MIN.toString()));
    boolean fire = remaining <= 0 && !now.toInstant().isBefore(retry);
    if (fire) state.setProperty("retryAfter", now.toInstant().plusSeconds(60).toString());
    return new Decision(state, fire, Math.max(0, remaining));
  }
}
