package nightguard.core;

import java.io.*;
import java.util.*;
import nightguard.config.Settings;

/** Solicita ao systemd um desligamento controlado, respeitando as opções da configuração. */
public final class ShutdownManager {
  private final CommandRunner runner;

  /** Recebe o executor que enviará o pedido ao systemd. */
  public ShutdownManager(CommandRunner runner) {
    this.runner = runner;
  }

  /** Solicita desligamento apenas se a execução não for simulação e houver autorização. */
  public void shutdown(Settings s, boolean simulation) throws IOException {
    if (simulation || !s.enabled() || !s.realShutdown()) return;
    // Nunca usa --force: o systemd encerra processos e desmonta os sistemas de arquivos.
    runner.run(
        List.of(
            "systemctl",
            "--no-ask-password",
            "--check-inhibitors=" + (s.force() ? "no" : "yes"),
            "poweroff"));
  }
}
