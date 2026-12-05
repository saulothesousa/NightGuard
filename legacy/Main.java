package nightguard;

import java.time.LocalTime;

/** Executa a versão inicial em linha de comando do monitor de horários. */
public class Main {
    /** Inicia um monitor com horários predefinidos e informa se o período está bloqueado. */
    public static void main(String[] args) {
        TimeMonitor monitor = new TimeMonitor (

            LocalTime.of(3, 0), // horário de desligamento (03:00)
            LocalTime.of(7, 0)   // horário de liberação (07:00)
        );

        if (monitor.estaBloqueado()) {
            System.out.println("O sistema está bloqueado.");
        } else {
            System.out.println("O sistema está liberado.");
        }
    }
}
