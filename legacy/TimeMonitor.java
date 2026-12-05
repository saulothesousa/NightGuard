package nightguard

import java.time.LocalTime;

/** Monitora o intervalo diário de bloqueio na versão inicial do aplicativo. */
public class TimeMonitor {
    private LocalTime horarioDesligamento;
    private LocalTime horarioLiberacao;

    /** Define os horários de início e liberação do intervalo monitorado. */
    public TimeMonitor (LocalTime desligamento, LocalTime liberacao) {
    this.horarioDesligamento = desligamento;
    this.horarioLiberacao = liberacao;

    }

    /** Informa se o horário local atual está no intervalo de bloqueio. */
    public boolean estaBloqueado() {
        LocalTime agora = LocalTime.now();

        return !agora.isBefore(horarioDesligamento)
            && agora.isBefore(horarioLiberacao);
    }

}