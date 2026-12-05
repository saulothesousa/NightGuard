package nightguard;

import static org.junit.jupiter.api.Assertions.*;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import nightguard.config.*;
import nightguard.core.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Testa as regras de horário, persistência, agendamento e segurança do núcleo do aplicativo. */
class CoreTest {
  @TempDir Path temp;

  /** Cria configurações habilitadas para o período noturno usado pelos cenários. */
  Settings enabled(int grace) {
    return new Settings(LocalTime.of(22, 0), LocalTime.of(6, 0), true, grace, true, true, true);
  }

  /** Converte uma data e hora de teste para o fuso usado nos cenários determinísticos. */
  ZonedDateTime now(String s) {
    return LocalDateTime.parse(s).atZone(ZoneId.of("America/Belem"));
  }

  /** Verifica as bordas de um intervalo noturno que atravessa a meia-noite. */
  @Test
  void midnightBoundaries() {
    TimeMonitor m = new TimeMonitor(enabled(30));
    assertFalse(m.contains(LocalTime.of(21, 59)));
    assertTrue(m.contains(LocalTime.of(22, 0)));
    assertTrue(m.contains(LocalTime.MIDNIGHT));
    assertTrue(m.contains(LocalTime.of(5, 59)));
    assertFalse(m.contains(LocalTime.of(6, 0)));
  }

  /** Verifica as bordas de um intervalo de descanso dentro do mesmo dia. */
  @Test
  void daytimeBoundaries() {
    TimeMonitor m = new TimeMonitor(LocalTime.of(3, 0), LocalTime.of(7, 0));
    assertTrue(m.contains(LocalTime.of(3, 0)));
    assertFalse(m.contains(LocalTime.of(2, 59)));
    assertFalse(m.contains(LocalTime.of(7, 0)));
  }

  /** Confirma a rejeição de horários iguais, esperas inválidas e falta de autorização. */
  @Test
  void validation() {
    assertThrows(
        IllegalArgumentException.class, () -> new TimeMonitor(LocalTime.NOON, LocalTime.NOON));
    assertThrows(IllegalArgumentException.class, () -> enabled(-1));
    assertThrows(
        IllegalArgumentException.class,
        () -> new Settings(LocalTime.NOON, LocalTime.MIDNIGHT, true, 30, true, true, false));
  }

  /** Confirma que as configurações podem ser salvas e carregadas sem alteração. */
  @Test
  void roundtrip() throws Exception {
    SettingsManager m = new SettingsManager(temp);
    assertFalse(m.load().enabled());
    m.save(enabled(120));
    assertEquals(enabled(120), m.load());
  }

  /** Garante que um arquivo de configuração inválido falha explicitamente ao carregar. */
  @Test
  void invalidFileFailsClosed() throws Exception {
    Files.writeString(temp.resolve("settings.properties"), "enabled=banana\n");
    assertThrows(IOException.class, () -> new SettingsManager(temp).load());
  }

  /** Verifica a espera inicial, o pedido de desligamento e o intervalo de nova tentativa. */
  @Test
  void startupGraceAndRetry() {
    GuardEngine e = new GuardEngine();
    ZonedDateTime t = now("2026-10-24T23:00:00");
    var d = e.evaluate(enabled(30), t, new Properties(), "boot", false);
    assertFalse(d.shutdown());
    assertEquals(30, d.remaining());
    assertFalse(e.evaluate(enabled(30), t.plusSeconds(29), d.state(), "boot", false).shutdown());
    var fire = e.evaluate(enabled(30), t.plusSeconds(30), d.state(), "boot", false);
    assertTrue(fire.shutdown());
    assertFalse(e.evaluate(enabled(30), t.plusSeconds(31), fire.state(), "boot", false).shutdown());
    assertTrue(e.evaluate(enabled(30), t.plusSeconds(90), fire.state(), "boot", false).shutdown());
  }

  /** Confirma que um acionamento programado solicita desligamento sem espera inicial. */
  @Test
  void scheduledImmediate() {
    assertTrue(
        new GuardEngine()
            .evaluate(enabled(30), now("2026-10-24T22:00:00"), new Properties(), "boot", true)
            .shutdown());
  }

  /** Verifica que uma espera configurada como zero permite desligar imediatamente. */
  @Test
  void graceZero() {
    assertTrue(
        new GuardEngine()
            .evaluate(enabled(0), now("2026-10-24T23:00:00"), new Properties(), "boot", false)
            .shutdown());
  }

  /** Garante que a mudança de data à meia-noite não reinicia a espera do mesmo período. */
  @Test
  void midnightDoesNotResetGrace() {
    GuardEngine e = new GuardEngine();
    var d = e.evaluate(enabled(120), now("2026-10-24T23:59:30"), new Properties(), "boot", false);
    var next = e.evaluate(enabled(120), now("2026-10-25T00:00:30"), d.state(), "boot", false);
    assertEquals(60, next.remaining());
  }

  /** Confirma que uma nova inicialização do sistema inicia uma espera independente. */
  @Test
  void rebootGetsFreshGrace() {
    GuardEngine e = new GuardEngine();
    var d = e.evaluate(enabled(30), now("2026-10-24T23:00:00"), new Properties(), "a", false);
    assertEquals(
        30, e.evaluate(enabled(30), now("2026-10-24T23:02:00"), d.state(), "b", false).remaining());
  }

  /** Garante que chegar ao horário de liberação cancela a espera de desligamento pendente. */
  @Test
  void releaseCancelsPending() {
    GuardEngine e = new GuardEngine();
    var d = e.evaluate(enabled(120), now("2026-10-25T05:59:30"), new Properties(), "boot", false);
    var release = e.evaluate(enabled(120), now("2026-10-25T06:00:00"), d.state(), "boot", false);
    assertFalse(release.shutdown());
    assertNotNull(release.state().getProperty("lastFree"));
  }

  /** Verifica o comportamento do motor diante de avanços e retrocessos no relógio. */
  @Test
  void forwardJumpEnforcesAndBackwardWaits() {
    GuardEngine e = new GuardEngine();
    var d = e.evaluate(enabled(30), now("2026-10-24T23:00:00"), new Properties(), "boot", false);
    assertTrue(
        e.evaluate(enabled(30), now("2026-10-24T23:10:00"), d.state(), "boot", false).shutdown());
    assertFalse(
        e.evaluate(enabled(30), now("2026-10-24T22:59:00"), d.state(), "boot", false).shutdown());
  }

  /** Garante que desligar a proteção limpa o estado e impede qualquer desligamento. */
  @Test
  void disabledClearsState() {
    assertFalse(
        new GuardEngine()
            .evaluate(
                enabled(30).withEnabled(false),
                now("2026-10-24T23:00:00"),
                new Properties(),
                "boot",
                true)
            .shutdown());
  }

  /** Confirma que uma simulação não executa comandos externos de desligamento. */
  @Test
  void simulationNeverExecutes() throws Exception {
    List<List<String>> calls = new ArrayList<>();
    ShutdownManager manager = new ShutdownManager(calls::add);
    manager.shutdown(enabled(30), true);
    manager.shutdown(Settings.defaults(), false);
    assertTrue(calls.isEmpty());
  }

  /** Confirma que o pedido usa systemd sem o argumento de força bruta. */
  @Test
  void poweroffUsesSafeSystemd() throws Exception {
    List<List<String>> calls = new ArrayList<>();
    new ShutdownManager(calls::add).shutdown(enabled(30), false);
    assertEquals(
        List.of("systemctl", "--no-ask-password", "--check-inhibitors=no", "poweroff"),
        calls.getFirst());
    assertFalse(calls.getFirst().contains("--force"));
  }

  /** Confirma a geração dos avisos e a ativação do temporizador diário. */
  @Test
  void scheduleIncludesAllWarnings() throws Exception {
    Files.writeString(temp.resolve("nightguard-watch.service"), "[Service]\n");
    List<List<String>> calls = new ArrayList<>();
    new ScheduleManager(temp, calls::add).apply(enabled(30));
    assertTrue(Files.readString(temp.resolve("nightguard-warning-30.timer")).contains("21:59:30"));
    assertTrue(
        Files.readString(temp.resolve("nightguard-warning-1200.timer")).contains("21:40:00"));
    assertTrue(
        calls.stream()
            .anyMatch(c -> c.contains("enable") && c.contains("nightguard-shutdown.timer")));
  }

  /** Garante que desativar a rotina interrompe e desabilita todos os temporizadores. */
  @Test
  void disableStopsEveryTimer() throws Exception {
    Files.writeString(temp.resolve("nightguard-watch.service"), "");
    List<List<String>> calls = new ArrayList<>();
    new ScheduleManager(temp, calls::add).apply(Settings.defaults());
    assertEquals("stop", calls.getFirst().get(2));
    assertTrue(calls.getFirst().containsAll(ScheduleManager.TIMERS));
    assertEquals("disable", calls.get(1).get(2));
  }

  /** Confirma que uma falha ao aplicar a agenda mantém a proteção desativada. */
  @Test
  void transactionFailureLeavesProtectionOff() throws Exception {
    Path units = temp.resolve("units");
    Files.createDirectories(units);
    Files.writeString(units.resolve("nightguard-watch.service"), "");
    SettingsManager manager = new SettingsManager(temp.resolve("config"));
    var service =
        new ConfigurationService(
            manager,
            new ScheduleManager(
                units,
                c -> {
                  throw new IOException("offline");
                }));
    assertThrows(IOException.class, () -> service.save(enabled(30)));
    assertFalse(manager.load().enabled());
  }

  /** Garante que o bloqueio impede a execução simultânea de dois motores. */
  @Test
  void lockPreventsDuplicateEngine() throws Exception {
    SettingsManager manager = new SettingsManager(temp);
    try (var first = manager.lock("engine")) {
      assertNotNull(first);
      assertNull(manager.lock("engine"));
    }
  }

  /** Verifica o acionamento imediato ao transitar do período livre para o de descanso. */
  @Test
  void systemWatchTransitionIsImmediate() {
    GuardEngine e = new GuardEngine();
    var free = e.evaluate(enabled(30), now("2026-10-24T21:59:57"), new Properties(), "boot", false);
    assertTrue(
        e.evaluate(enabled(30), now("2026-10-24T22:00:02"), free.state(), "boot", false)
            .shutdown());
  }

  /** Confirma que retornar ao sistema durante o descanso aplica a espera configurada. */
  @Test
  void resumeInBlockedWindowGetsGrace() {
    GuardEngine e = new GuardEngine();
    var free = e.evaluate(enabled(30), now("2026-10-24T21:59:57"), new Properties(), "boot", false);
    assertEquals(
        30,
        e.evaluate(enabled(30), now("2026-10-24T23:00:00"), free.state(), "boot", false)
            .remaining());
  }

  /** Confirma o cálculo do próximo desligamento atravessando uma mudança de horário de verão. */
  @Test
  void daylightSavingNextShutdown() {
    TimeMonitor m = new TimeMonitor(LocalTime.of(22, 0), LocalTime.of(6, 0));
    ZonedDateTime now = ZonedDateTime.of(2026, 10, 24, 23, 0, 0, 0, ZoneId.of("Europe/Berlin"));
    assertEquals(LocalTime.of(22, 0), m.nextShutdown(now).toLocalTime());
    assertEquals(24, Duration.between(now, m.nextShutdown(now)).toHours());
  }
}
