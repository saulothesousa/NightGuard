package nightguard;
import java.time.*;
/** Calcula o estado e a próxima mudança de um intervalo diário de descanso. */
public final class TimeMonitor {
    private final LocalTime start, end;
    /** Cria o monitor com início e fim diferentes para o intervalo diário. */
    public TimeMonitor(LocalTime start, LocalTime end) {
        if(start.equals(end)) throw new IllegalArgumentException("Os horários devem ser diferentes.");
        this.start=start; this.end=end;
    }
    /** Informa se o horário atual está dentro do intervalo de bloqueio. */
    public boolean estaBloqueado() { return contains(LocalTime.now()); }
    /** Verifica se o horário informado está bloqueado, inclusive em intervalos noturnos. */
    public boolean contains(LocalTime now) {
        return start.isBefore(end) ? !now.isBefore(start)&&now.isBefore(end) : !now.isBefore(start)||now.isBefore(end);
    }
    /** Calcula o próximo início ou fim do intervalo a partir do instante recebido. */
    public LocalDateTime nextChange(LocalDateTime now) {
        LocalDateTime next=now.toLocalDate().atTime(contains(now.toLocalTime())?end:start);
        return next.isAfter(now)?next:next.plusDays(1);
    }
}
