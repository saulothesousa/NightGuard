package nightguard.config;

import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Lê, grava e sincroniza os arquivos de configuração e estado do NightGuard. */
public final class SettingsManager {
  private final Path dir;

  /** Usa o diretório definido pela propriedade do sistema ou o padrão do usuário. */
  public SettingsManager() {
    this(
        Path.of(
            System.getProperty(
                "nightguard.config", System.getProperty("user.home") + "/.config/nightguard")));
  }

  /** Usa o diretório informado, permitindo isolar configurações em testes. */
  public SettingsManager(Path dir) {
    this.dir = dir;
  }

  /** Informa o diretório usado para os arquivos do aplicativo. */
  public Path dir() {
    return dir;
  }

  /** Carrega e valida as configurações persistidas ou devolve os valores padrão. */
  public Settings load() throws IOException {
    Path path = dir.resolve("settings.properties");
    if (!Files.exists(path)) return Settings.defaults();
    Properties p = new Properties();
    try (var in = Files.newInputStream(path)) {
      p.load(in);
    }
    try {
      return new Settings(
          LocalTime.parse(p.getProperty("shutdown", "03:00")),
          LocalTime.parse(p.getProperty("release", "07:00")),
          bool(p, "enabled", false),
          Integer.parseInt(p.getProperty("bootGraceSeconds", "30")),
          bool(p, "warnings", true),
          // Instalações antigas gravavam force=true por padrão, sem escolha explícita; a migração
          // as coloca no modo normal e seguro de desligamento.
          "2".equals(p.getProperty("shutdownModeVersion")) && bool(p, "force", false),
          bool(p, "realShutdown", false));
    } catch (RuntimeException e) {
      throw new IOException("Configuração inválida: " + e.getMessage(), e);
    }
  }

  /** Converte uma propriedade textual estrita em booleano ou usa o valor alternativo. */
  private static boolean bool(Properties p, String key, boolean fallback) {
    String s = p.getProperty(key, "" + fallback);
    if (!s.equals("true") && !s.equals("false"))
      throw new IllegalArgumentException(key + " deve ser true ou false");
    return Boolean.parseBoolean(s);
  }

  /** Salva as configurações no formato de propriedades. */
  public void save(Settings s) throws IOException {
    Properties p = new Properties();
    p.setProperty("shutdown", s.shutdown().toString());
    p.setProperty("release", s.release().toString());
    p.setProperty("enabled", "" + s.enabled());
    p.setProperty("bootGraceSeconds", "" + s.bootGraceSeconds());
    p.setProperty("warnings", "" + s.warnings());
    p.setProperty("force", "" + s.force());
    p.setProperty("shutdownModeVersion", "2");
    p.setProperty("realShutdown", "" + s.realShutdown());
    store(dir.resolve("settings.properties"), p);
  }

  /** Grava propriedades por substituição atômica para evitar arquivos parcialmente escritos. */
  public static void store(Path target, Properties p) throws IOException {
    Files.createDirectories(target.getParent());
    Path tmp = Files.createTempFile(target.getParent(), ".nightguard-", ".tmp");
    try {
      try (var out = Files.newOutputStream(tmp)) {
        p.store(out, "NightGuard");
      }
      try {
        Files.move(
            tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException e) {
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(tmp);
    }
  }

  /** Tenta obter um bloqueio exclusivo com o nome informado. */
  public Lock lock(String name) throws IOException {
    Files.createDirectories(dir);
    FileChannel channel =
        FileChannel.open(
            dir.resolve(name + ".lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
    try {
      FileLock lock = channel.tryLock();
      if (lock == null) {
        channel.close();
        return null;
      }
      return new Lock(channel, lock);
    } catch (OverlappingFileLockException e) {
      channel.close();
      return null;
    }
  }

  /** Agrupa o canal e o bloqueio para que ambos sejam liberados ao fechar o recurso. */
  public record Lock(FileChannel channel, FileLock lock) implements AutoCloseable {
    /** Libera o bloqueio e fecha o canal associado. */
    public void close() throws IOException {
      lock.release();
      channel.close();
    }
  }
}
