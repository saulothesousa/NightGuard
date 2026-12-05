package nightguard.ui;

import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import javafx.animation.*;
import javafx.application.*;
import javafx.concurrent.Task;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;
import nightguard.config.*;
import nightguard.core.*;
import nightguard.notification.*;

/** Implementa a interface principal para configurar, acompanhar e testar a proteção do NightGuard. */
public final class MainWindow extends Application {
  private final SettingsManager manager = new SettingsManager();
  private final ScheduleManager schedule = new ScheduleManager();
  private final NotificationManager notifications = new NotificationManager();
  private Settings current;
  private SettingsManager.Lock uiLock;
  private Stage stage;
  private Timeline refresh, simulation;
  private CountdownWindow simWindow;
  private final Label status = new Label(),
      countdown = new Label(),
      period = new Label(),
      feedback = new Label(),
      clock = new Label(),
      authorization = new Label();
  private final TextField start = new TextField(), end = new TextField();
  private final Button toggle = new Button(), save = new Button("Salvar configurações");
  private final TextArea activity = new TextArea();
  private String noticeId = "";
  private SettingsWindow.Advanced advanced;
  private boolean busy, simulationCompleted;
  private int simulationWarnings;

  /** Inicia a aplicação JavaFX com os argumentos recebidos pela linha de comando. */
  public static void launchUi(String[] args) {
    launch(args);
  }

  /** Prepara a interface, carrega a configuração e inicia as atualizações periódicas. */
  @Override
  public void start(Stage stage) throws Exception {
    this.stage = stage;
    uiLock = manager.lock("ui");
    if (uiLock == null) {
      Files.writeString(manager.dir().resolve("show.request"), "show");
      Platform.exit();
      return;
    }
    Platform.setImplicitExit(false);
    try {
      current = manager.load();
    } catch (Exception e) {
      showError(e);
      Platform.exit();
      return;
    }
    advanced =
        new SettingsWindow.Advanced(
            current.bootGraceSeconds(), current.warnings(), current.force());
    start.setText(current.shutdown().toString());
    end.setText(current.release().toString());
    Label brand = new Label("◐  NIGHTGUARD");
    brand.getStyleClass().add("brand");
    Label tagline = new Label("Seu tempo de descanso merece proteção.");
    tagline.getStyleClass().add("muted");
    VBox title = new VBox(7, brand, tagline);
    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);
    clock.getStyleClass().add("clock");
    HBox header = new HBox(title, spacer, clock);
    header.setAlignment(Pos.CENTER_LEFT);
    Label eyebrow = new Label("SUA NOITE, NO SEU RITMO");
    eyebrow.getStyleClass().add("eyebrow");
    status.getStyleClass().add("heading");
    period.getStyleClass().add("muted");
    countdown.getStyleClass().add("countdown");
    Label counterLabel = new Label("ATÉ O PRÓXIMO DESLIGAMENTO");
    counterLabel.getStyleClass().add("eyebrow");
    toggle.getStyleClass().add("primary");
    toggle.setMaxWidth(Double.MAX_VALUE);
    toggle.setOnAction(e -> toggleProtection());
    authorization.setWrapText(true);
    authorization.getStyleClass().add("muted");
    VBox left =
        new VBox(
            18,
            eyebrow,
            status,
            period,
            new Separator(),
            counterLabel,
            countdown,
            authorization,
            toggle);
    left.getStyleClass().add("card");
    left.setMinWidth(320);
    Label routine = new Label("Configure sua rotina");
    routine.getStyleClass().add("section-title");
    start.setPromptText("03:00");
    end.setPromptText("07:00");
    start.setPrefColumnCount(8);
    end.setPrefColumnCount(8);
    Label hint =
        new Label(
            "Horário local · todos os dias\nIntervalos que passam da meia-noite são aceitos.");
    hint.getStyleClass().add("muted");
    hint.setWrapText(true);
    save.getStyleClass().add("primary");
    save.setMaxWidth(Double.MAX_VALUE);
    save.setOnAction(e -> saveDraft(current.enabled()));
    Button settings = new Button("⚙  Configurações padrão");
    settings.setMaxWidth(Double.MAX_VALUE);
    settings.setOnAction(
        e -> {
          try {
            new SettingsWindow()
                .show(draft(false))
                .ifPresent(
                    value -> {
                      advanced = value;
                      log("Opções alteradas. Clique em Salvar configurações.");
                    });
          } catch (Exception ex) {
            showError(ex);
          }
        });
    VBox right =
        new VBox(
            13,
            routine,
            new Label("◷  Horário de desligamento"),
            start,
            new Label("☀  Horário de liberação"),
            end,
            hint,
            save,
            settings);
    right.getStyleClass().add("card");
    right.setMinWidth(300);
    GridPane cards = new GridPane();
    cards.setHgap(22);
    ColumnConstraints a = new ColumnConstraints();
    a.setPercentWidth(50);
    ColumnConstraints b = new ColumnConstraints();
    b.setPercentWidth(50);
    cards.getColumnConstraints().addAll(a, b);
    cards.add(left, 0, 0);
    cards.add(right, 1, 0);
    GridPane.setFillWidth(left, true);
    GridPane.setFillWidth(right, true);
    Button test = new Button("▷  Testar avisos · 2 minutos");
    test.setOnAction(e -> simulate());
    Button cancel = new Button("Interromper teste");
    cancel.setOnAction(e -> stopSimulation());
    Button sleep = new Button("☾  Dormir por...");
    sleep.setOnAction(e -> scheduleSleep());
    Button cancelSleep = new Button("Cancelar descanso temporário");
    cancelSleep.setOnAction(e -> cancelSleepPlan());
    Button exit = new Button("Encerrar interface");
    exit.setOnAction(
        e -> {
          log("Agendamento permanece no systemd.");
          Platform.exit();
        });
    HBox tools = new HBox(12, test, cancel, sleep, cancelSleep, exit);
    activity.setEditable(false);
    activity.setPrefRowCount(3);
    activity.setWrapText(true);
    feedback.setWrapText(true);
    feedback.getStyleClass().add("muted");
    VBox bottom = new VBox(12, tools, feedback, activity);
    VBox root = new VBox(24, header, cards, bottom);
    root.getStyleClass().add("app");
    ScrollPane scroll = new ScrollPane(root);
    scroll.setFitToWidth(true);
    scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    Scene scene = new Scene(scroll, 960, 790);
    scene.getStylesheets().add(getClass().getResource("/styles/nightguard.css").toExternalForm());
    stage.setScene(scene);
    stage.setTitle("NightGuard · Descanso programado");
    stage.setMinWidth(760);
    stage.setMinHeight(620);
    stage.setOnCloseRequest(e -> Platform.exit());
    refresh = new Timeline(new KeyFrame(Duration.seconds(1), e -> refresh()));
    refresh.setCycleCount(Animation.INDEFINITE);
    refresh.play();
    refresh();
    log("Interface pronta. Fechar a janela encerra a interface; a proteção continua no systemd.");
    if (!getParameters().getRaw().contains("--background")) {
      stage.show();
      stage.centerOnScreen();
    }
    if (getParameters().getRaw().contains("--smoke"))
      Platform.runLater(
          () -> {
            try {
              stage.getScene().getRoot().applyCss();
              stage.getScene().getRoot().layout();
              javafx.scene.image.WritableImage image = stage.getScene().snapshot(null);
              java.awt.image.BufferedImage png =
                  new java.awt.image.BufferedImage(
                      (int) image.getWidth(),
                      (int) image.getHeight(),
                      java.awt.image.BufferedImage.TYPE_INT_ARGB);
              for (int y = 0; y < image.getHeight(); y++)
                for (int x = 0; x < image.getWidth(); x++)
                  png.setRGB(x, y, image.getPixelReader().getArgb(x, y));
              javax.imageio.ImageIO.write(
                  png,
                  "png",
                  new java.io.File(
                      System.getProperty("nightguard.snapshot", "nightguard-preview.png")));
              System.out.println("JAVAFX_SMOKE_OK");
              if (Boolean.getBoolean("nightguard.smokeSimulation")) {
                simulate();
                PauseTransition finish = new PauseTransition(Duration.seconds(8));
                finish.setOnFinished(
                    event -> {
                      System.out.println(activity.getText());
                      System.out.println(
                          simulationCompleted && simulationWarnings == 4
                              ? "JAVAFX_SIMULATION_OK"
                              : "JAVAFX_SIMULATION_INTERRUPTED");
                      Platform.exit();
                    });
                finish.play();
              } else Platform.exit();
            } catch (Exception e) {
              e.printStackTrace();
              Platform.exit();
            }
          });
  }

  /** Cria uma configuração provisória a partir dos campos e opções atuais da interface. */
  private Settings draft(boolean enabled) {
    try {
      return new Settings(
          LocalTime.parse(
              start.getText().trim(),
              DateTimeFormatter.ofPattern("HH:mm")
                  .withResolverStyle(java.time.format.ResolverStyle.STRICT)),
          LocalTime.parse(
              end.getText().trim(),
              DateTimeFormatter.ofPattern("HH:mm")
                  .withResolverStyle(java.time.format.ResolverStyle.STRICT)),
          enabled,
          advanced.grace(),
          advanced.warnings(),
          advanced.force(),
          current.realShutdown());
    } catch (Exception e) {
      throw new IllegalArgumentException(
          "Informe horários válidos no formato HH:mm. " + e.getMessage());
    }
  }

  /** Valida e salva o rascunho, exibindo uma mensagem caso ocorra uma falha. */
  private void saveDraft(boolean enabled) {
    try {
      persist(draft(enabled));
    } catch (Exception e) {
      showError(e);
    }
  }

  /** Alterna a proteção após verificar instalação e autorização para desligamento real. */
  private void toggleProtection() {
    try {
      if (current.enabled()) {
        persist(manager.load().withEnabled(false));
        return;
      }
      if (!schedule.installed()) {
        showError(
            new IllegalStateException(
                "Instale pelo scripts/install.sh antes de ativar. Você pode testar os avisos"
                    + " agora."));
        return;
      }
      Settings candidate = draft(false);
      if (!candidate.realShutdown()) {
        Alert alert =
            new Alert(
                Alert.AlertType.CONFIRMATION,
                "Ao ativar, o computador será desligado automaticamente nos horários escolhidos,"
                    + " mesmo com esta janela fechada.\n\n"
                    + "Encerramento de aplicativos: "
                    + (candidate.force()
                        ? "imediato; ignora pedidos de adiamento dos aplicativos"
                        : "normal; aplicativos e dispositivos podem solicitar tempo para fechar")
                    + ".\n\nSe já estiver no período de descanso, haverá "
                    + candidate.bootGraceSeconds()
                    + " segundos de espera. Autorizar desligamento real e ativar?",
                ButtonType.YES,
                ButtonType.NO);
        alert.setTitle("Autorizar desligamento automático");
        if (alert.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        candidate = candidate.withAuthorization(true);
      }
      persist(candidate.withEnabled(true));
    } catch (Exception e) {
      showError(e);
    }
  }

  /** Persiste a configuração em segundo plano e atualiza a interface ao concluir. */
  private void persist(Settings candidate) {
    if (busy) return;
    busy = true;
    toggle.setDisable(true);
    save.setDisable(true);
    Task<Void> task =
        new Task<>() {
          /** Executa a gravação e a atualização dos temporizadores fora da thread JavaFX. */
          protected Void call() throws Exception {
            new ConfigurationService(manager, schedule).save(candidate);
            return null;
          }
        };
    task.setOnSucceeded(
        e -> {
          busy = false;
          toggle.setDisable(false);
          save.setDisable(false);
          current = candidate;
          log(
              candidate.enabled()
                  ? "Proteção ativada. O systemd gerencia os desligamentos."
                  : "Rotina salva. Proteção desativada.");
          refresh();
        });
    task.setOnFailed(
        e -> {
          busy = false;
          toggle.setDisable(false);
          save.setDisable(false);
          showError(task.getException());
          refresh();
        });
    Thread thread = new Thread(task, "nightguard-save");
    thread.setDaemon(true);
    thread.start();
  }

  /** Atualiza o relógio, o estado, os avisos e as informações de planos temporários. */
  private void refresh() {
    try {
      current = manager.load();
      ZonedDateTime now = ZonedDateTime.now();
      TimeMonitor monitor = new TimeMonitor(current);
      clock.setText(now.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
      status.setText(current.enabled() ? "● Proteção ativa" : "○ Proteção desativada");
      period.setText(
          monitor.contains(now.toLocalTime())
              ? "Período de descanso · liberação às " + current.release()
              : "Período livre · descanse às " + current.shutdown());
      long seconds = java.time.Duration.between(now, monitor.nextShutdown(now)).getSeconds();
      countdown.setText(
          String.format("%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60));
      toggle.setText(current.enabled() ? "Desativar desligamento automático" : "Ativar desligamento automático");
      authorization.setText(
          current.enabled()
              ? "Agendamento independente da janela.\nAvisos: "
                  + (current.warnings() ? "ativados" : "desativados")
              : "Nenhum desligamento será executado enquanto a proteção estiver desativada.");
      feedback.setText(
          (schedule.installed()
                  ? "Integração systemd instalada"
                  : "Prévia local · instale para ativar a proteção")
              + "  •  "
              + (simulation != null
                  ? "SIMULAÇÃO EM ANDAMENTO · proteção real preservada"
                  : "Configuração: " + manager.dir()));
      Optional<SleepPlan> temporary = new SleepPlanManager(manager).load();
      temporary.ifPresent(plan -> {
        if (plan.isExpired(Instant.now())) {
          try { new SleepPlanManager(manager).clear(); schedule.cancelSleepPlan(); }
          catch (Exception ignored) { log("Plano temporário expirado; limpeza será repetida pelo watchdog."); }
        } else if (!plan.isBlocking(Instant.now())) {
          feedback.setText(feedback.getText() + "  •  Dormir por agendado");
        } else {
          feedback.setText(feedback.getText() + "  •  Descanso temporário ativo");
        }
      });
      Path request = manager.dir().resolve("show.request");
      if (Files.deleteIfExists(request)) {
        stage.show();
        stage.toFront();
      }
      Properties notice = GuardService.read(manager.dir().resolve("notice.properties"));
      String id = notice.getProperty("id", "");
      if (!id.isEmpty() && !id.equals(noticeId)) {
        noticeId = id;
        Instant deadline = Instant.parse(notice.getProperty("deadline"));
        if (current.enabled() && deadline.isAfter(Instant.now())) {
          if ("boot".equals(notice.getProperty("type")))
            new CountdownWindow(notice.getProperty("message"), deadline, false, () -> {}).show();
          else notifications.show(notice.getProperty("message"), deadline, false);
          log(notice.getProperty("message"));
        }
      }
    } catch (Exception e) {
      feedback.setText("Falha ao ler estado: " + e.getMessage());
    }
  }

  /** Abre o formulário para agendar um descanso temporário sem modificar a rotina diária. */
  private void scheduleSleep() {
    try {
      new SleepWindow().show().ifPresent(this::persistSleepPlan);
    } catch (Exception error) {
      showError(error);
    }
  }

  /** Persiste o plano temporário e solicita ao systemd a criação de seu temporizador único. */
  private void persistSleepPlan(SleepWindow.Durations durations) {
    try {
      if (!schedule.installed()) throw new IllegalStateException("Instale o NightGuard antes de programar um descanso.");
      Settings authorized = current;
      if (!authorized.realShutdown()) {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
            "Esse modo desligará o computador no horário escolhido usando o encerramento seguro do sistema. "
                + "Aplicativos podem pedir para salvar o trabalho. Autorizar desligamento automático?",
            ButtonType.YES, ButtonType.NO);
        confirmation.setTitle("Autorizar 'Dormir por'");
        if (confirmation.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        authorized = authorized.withAuthorization(true);
        manager.save(authorized);
        current = authorized;
      }
      Instant now = Instant.now();
      SleepPlan plan = new SleepPlan(now.plusSeconds(durations.shutdownInMinutes() * 60L), now.plusSeconds(durations.restForMinutes() * 60L));
      try (var lock = manager.lock("engine")) {
        if (lock == null) throw new IllegalStateException("Agendador ocupado. Tente novamente.");
        new SleepPlanManager(manager).save(plan);
        schedule.applySleepPlan(plan);
      }
      log("Dormir por agendado: desligamento em " + durations.shutdownInMinutes() + " min; liberação em " + durations.restForMinutes() + " min.");
      refresh();
    } catch (Exception error) {
      showError(error);
    }
  }

  /** Cancela o plano temporário e seu temporizador, mantendo intacta a rotina diária. */
  private void cancelSleepPlan() {
    try {
      SleepPlanManager plans = new SleepPlanManager(manager);
      if (plans.load().isEmpty()) {
        log("Nenhum descanso temporário está agendado.");
        return;
      }
      try (var lock = manager.lock("engine")) {
        if (lock == null) throw new IllegalStateException("Agendador ocupado. Tente novamente.");
        plans.clear();
        schedule.cancelSleepPlan();
      }
      log("Descanso temporário cancelado. A rotina diária não foi alterada.");
      refresh();
    } catch (Exception error) {
      showError(error);
    }
  }

  /** Executa uma demonstração acelerada dos avisos sem acionar desligamento real. */
  private void simulate() {
    if (simulation != null) {
      log("Já existe uma simulação em andamento.");
      return;
    }
    simulationCompleted = false;
    simulationWarnings = 1;
    Instant deadline = Instant.now().plusSeconds(120);
    simWindow =
        new CountdownWindow("Teste de avisos · 2 minutos", deadline, true, this::stopSimulation);
    simWindow.show();
    log("SIMULAÇÃO: avisos acelerados; nenhuma ação real será executada pelo teste.");
    notifications.show("SIMULAÇÃO · aviso de 20 minutos (acelerado)", deadline, true);
    final int[] elapsed = {0};
    simulation =
        new Timeline(
            new KeyFrame(
                Duration.seconds(1),
                e -> {
                  elapsed[0]++;
                  if (elapsed[0] == 30) {
                    simulationWarnings++;
                    notifications.show(
                        "SIMULAÇÃO · aviso de 10 minutos (acelerado)", deadline, true);
                    log("SIMULAÇÃO: segundo aviso exibido.");
                  }
                  if (elapsed[0] == 60) {
                    simulationWarnings++;
                    notifications.show(
                        "SIMULAÇÃO · aviso de 5 minutos (acelerado)", deadline, true);
                    log("SIMULAÇÃO: terceiro aviso exibido.");
                  }
                  if (elapsed[0] == 90) {
                    simulationWarnings++;
                    notifications.show(
                        "SIMULAÇÃO · últimos 30 segundos",
                        Boolean.getBoolean("nightguard.smokeSimulation")
                            ? Instant.now().plusSeconds(30)
                            : deadline,
                        true);
                    log("SIMULAÇÃO: contagem final exibida.");
                  }
                  if (elapsed[0] >= 120) {
                    simulationCompleted = true;
                    log("SIMULAÇÃO concluída. Nenhum comando de desligamento executado.");
                    stopSimulation();
                  }
                }));
    simulation.setCycleCount(Animation.INDEFINITE);
    if (Boolean.getBoolean("nightguard.smokeSimulation")) simulation.setRate(30);
    simulation.play();
  }

  /** Interrompe a simulação e fecha todas as janelas de aviso abertas por ela. */
  private void stopSimulation() {
    if (simulation != null) {
      simulation.stop();
      simulation = null;
      log("Simulação encerrada. Agendamento real preservado.");
    }
    notifications.cancelSimulation();
    if (simWindow != null) {
      CountdownWindow old = simWindow;
      simWindow = null;
      old.close();
    }
  }

  /** Acrescenta uma mensagem com horário ao histórico visível da interface. */
  private void log(String message) {
    activity.appendText(
        LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "  " + message + "\n");
  }

  /** Apresenta uma caixa de erro com a causa da operação que não pôde ser concluída. */
  private void showError(Throwable e) {
    Alert a =
        new Alert(
            Alert.AlertType.ERROR,
            e.getMessage() == null ? e.toString() : e.getMessage(),
            ButtonType.OK);
    a.setTitle("NightGuard · Não foi possível concluir");
    a.showAndWait();
  }

  /** Encerra os temporizadores da interface e libera o bloqueio exclusivo da janela. */
  @Override
  public void stop() throws Exception {
    if (refresh != null) refresh.stop();
    if (simulation != null) simulation.stop();
    if (uiLock != null) uiLock.close();
  }
}
