package nightguard.core;

import java.time.*;
import nightguard.config.Settings;

/** Calcula intervalos diários semiabertos, incluindo o início e excluindo a liberação. */
public final class TimeMonitor {
  private final LocalTime start, end;

  /** Cria o monitor com horários de início e fim, rejeitando horários iguais. */
  public TimeMonitor(LocalTime start, LocalTime end) {
    if (start.equals(end)) throw new IllegalArgumentException("Horários iguais");
    this.start = start;
    this.end = end;
  }

  /** Cria o monitor com os horários definidos nas configurações. */
  public TimeMonitor(Settings s) {
    this(s.shutdown(), s.release());
  }

  /** Verifica se o horário atual está dentro do intervalo de descanso. */
  public boolean estaBloqueado() {
    return contains(LocalTime.now());
  }

  /** Verifica se um horário está no intervalo, inclusive quando atravessa a meia-noite. */
  public boolean contains(LocalTime now) {
    return start.isBefore(end)
        ? !now.isBefore(start) && now.isBefore(end)
        : !now.isBefore(start) || now.isBefore(end);
  }

  /** Calcula o próximo início do descanso no fuso horário informado. */
  public ZonedDateTime nextShutdown(ZonedDateTime now) {
    ZonedDateTime next = now.toLocalDate().atTime(start).atZone(now.getZone());
    return next.isAfter(now)
        ? next
        : now.toLocalDate().plusDays(1).atTime(start).atZone(now.getZone());
  }

  /** Calcula o próximo horário de liberação no fuso horário informado. */
  public ZonedDateTime releaseAt(ZonedDateTime now) {
    ZonedDateTime next = now.toLocalDate().atTime(end).atZone(now.getZone());
    return next.isAfter(now)
        ? next
        : now.toLocalDate().plusDays(1).atTime(end).atZone(now.getZone());
  }

  /** Identifica a ocorrência do intervalo diário a que o instante pertence. */
  public String intervalKey(ZonedDateTime now) {
    LocalDate date = now.toLocalDate();
    if (start.isAfter(end) && now.toLocalTime().isBefore(end)) date = date.minusDays(1);
    return date + "/" + start + "/" + end;
  }
}
