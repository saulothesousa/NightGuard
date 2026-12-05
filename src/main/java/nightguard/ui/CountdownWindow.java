package nightguard.ui;

import java.time.*;
import javafx.animation.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;

/** Janela ampla de contagem regressiva usada no aviso final e na simulação segura. */
public final class CountdownWindow {
  private final Stage stage = new Stage();
  private final Timeline timer;

  /** Monta a janela, atualiza o tempo restante e permite ocultar ou cancelar a simulação. */
  public CountdownWindow(String title, Instant deadline, boolean test, Runnable cancel) {
    Label eyebrow =
        new Label(
            test ? "SIMULAÇÃO SEGURA · NENHUM DESLIGAMENTO" : "NIGHTGUARD · DESCANSO PROGRAMADO");
    eyebrow.getStyleClass().add("eyebrow");
    Label heading = new Label(title);
    heading.getStyleClass().add("heading");
    Label digits = new Label();
    digits.getStyleClass().add("countdown");
    Label help =
        new Label(
            test
                ? "Esta janela apenas demonstra os avisos."
                : "Salve seus arquivos. O desligamento é controlado pelo systemd.");
    help.setWrapText(true);
    Button close = new Button(test ? "Interromper simulação" : "Entendi · ocultar aviso");
    close.setOnAction(
        e -> {
          if (test) cancel.run();
          stage.close();
        });
    VBox box = new VBox(22, eyebrow, heading, digits, help, close);
    box.getStyleClass().add("countdown-card");
    Scene scene = new Scene(box, 650, 390);
    scene.getStylesheets().add(getClass().getResource("/styles/nightguard.css").toExternalForm());
    stage.setScene(scene);
    stage.setTitle(test ? "NightGuard · Simulação" : "NightGuard · Desligamento");
    stage.setAlwaysOnTop(true);
    stage.setMinWidth(560);
    stage.setMinHeight(350);
    Runnable update =
        () -> {
          long secs = Math.max(0, java.time.Duration.between(Instant.now(), deadline).getSeconds());
          digits.setText(String.format("%02d:%02d", secs / 60, secs % 60));
          if (secs == 0) {
            help.setText(
                test
                    ? "Simulação concluída. Nenhuma ação foi executada."
                    : "Desligamento solicitado. Consulte o status se o sistema permanecer ligado.");
          }
        };
    timer = new Timeline(new KeyFrame(Duration.seconds(1), e -> update.run()));
    timer.setCycleCount(Animation.INDEFINITE);
    stage.setOnHidden(
        e -> {
          timer.stop();
          if (test) cancel.run();
        });
    update.run();
    timer.play();
  }

  /** Mostra a janela centralizada e solicita foco para ela. */
  public void show() {
    stage.show();
    stage.centerOnScreen();
    stage.requestFocus();
  }

  /** Fecha a janela e interrompe a atualização associada. */
  public void close() {
    stage.close();
  }
}
