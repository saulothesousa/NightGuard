package nightguard.core;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Abstrai a execução de comandos externos para permitir implementação real e substitutos de teste. */
@FunctionalInterface
public interface CommandRunner {
  /** Executa o comando informado ou comunica a falha por uma exceção de entrada/saída. */
  void run(List<String> command) throws IOException;

  /** Cria o executor de sistema, com limite de tempo e validação do código de saída. */
  static CommandRunner system() {
    return command -> {
      Process process =
          new ProcessBuilder(command)
              .redirectOutput(ProcessBuilder.Redirect.DISCARD)
              .redirectError(ProcessBuilder.Redirect.DISCARD)
              .start();
      try {
        if (!process.waitFor(15, TimeUnit.SECONDS)) {
          process.destroyForcibly();
          throw new IOException("Tempo esgotado: " + String.join(" ", command));
        }
        if (process.exitValue() != 0)
          throw new IOException(
              "Comando falhou ("
                  + process.exitValue()
                  + "): "
                  + String.join(" ", command)
                  + ". Consulte journalctl e as permissões do logind.");
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IOException(e);
      }
    };
  }
}
