package nightguard.notification;

import java.time.*;
import javafx.animation.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;
import nightguard.ui.CountdownWindow;

/** Exibe avisos JavaFX e acompanha as janelas de teste para encerrá-las ao cancelar a simulação. */
public final class NotificationManager {
  private final java.util.List<Runnable> simulationWindows = new java.util.ArrayList<>();

  /** Fecha todas as janelas registradas durante a simulação. */
  public void cancelSimulation() {
    var windows = new java.util.ArrayList<>(simulationWindows);
    simulationWindows.clear();
    windows.forEach(Runnable::run);
  }

  /** Exibe o aviso como contagem regressiva ou janela simples conforme o prazo restante. */
  public void show(String text, Instant deadline, boolean test) {
    long seconds = java.time.Duration.between(Instant.now(), deadline).getSeconds();
    if (seconds <= 35) {
      CountdownWindow window = new CountdownWindow(text, deadline, test, () -> {});
      if (test) simulationWindows.add(window::close);
      window.show();
      return;
    }
    Stage stage = new Stage();
    if (test) simulationWindows.add(stage::close);
    Label heading = new Label(test ? "◐  SIMULAÇÃO SEGURA" : "◐  HORA DE DESACELERAR");
    heading.getStyleClass().add("eyebrow");
    Label message = new Label(text);
    message.getStyleClass().add("heading");
    message.setWrapText(true);
    Label detail = new Label("Salve seus arquivos e conclua seus trabalhos.");
    Button dismiss = new Button("Entendi");
    dismiss.setOnAction(e -> stage.close());
    VBox root = new VBox(24, heading, message, detail, dismiss);
    root.getStyleClass().add("countdown-card");
    Scene scene = new Scene(root, 630, 320);
    scene.getStylesheets().add(getClass().getResource("/styles/nightguard.css").toExternalForm());
    stage.setTitle("NightGuard · Aviso");
    stage.setScene(scene);
    stage.setAlwaysOnTop(true);
    stage.show();
    stage.centerOnScreen();
    PauseTransition timeout = new PauseTransition(Duration.seconds(20));
    timeout.setOnFinished(e -> stage.close());
    timeout.play();
  }
}
