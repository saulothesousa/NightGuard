package nightguard.core;

import java.io.*;
import java.util.*;
import nightguard.config.Settings;

/**
 * Solicita o desligamento controlado do sistema operacional.
 *
 * <p>O modo normal respeita bloqueios de aplicativos; o imediato os ignora após autorização.
 * Ambos usam a transação do systemd para sincronizar e desmontar os sistemas de arquivos.
 */
public final class ShutdownManager {
  private final CommandRunner runner;

  /** Recebe o executor que enviará o pedido ao systemd. */
  public ShutdownManager(CommandRunner runner) {
    this.runner = runner;
  }

  /**
   * Solicita ao logind/systemd o desligamento após a transação normal do sistema.
   *
   * <p>No modo normal, um aplicativo ou dispositivo montado pode adiar o desligamento. O modo
   * imediato ignora esses bloqueios, mas ainda permite ao systemd encerrar serviços e desmontar
   * os dispositivos.
   */
  public void shutdown(Settings s, boolean simulation) throws IOException {
    if (simulation || !s.enabled() || !s.realShutdown()) return;
    requestPoweroff(s.force());
  }

  /** Solicita o desligamento do plano temporário usando o modo autorizado nas configurações. */
  public void shutdownTemporary(Settings s, boolean simulation) throws IOException {
    if (simulation || !s.realShutdown()) return;
    requestPoweroff(s.force());
  }

  /** Solicita o desligamento normal ou, se escolhido explicitamente, o modo imediato. */
  private void requestPoweroff(boolean currentModeIsImmediate) throws IOException {
    runner.run(
        List.of(
            "systemctl",
            "--no-ask-password",
            "--check-inhibitors=" + (currentModeIsImmediate ? "no" : "yes"),
            "poweroff"));
  }
}
