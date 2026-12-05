package nightguard.ui;

import java.util.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Coleta os dois intervalos usados pelo modo temporário "Dormir por". */
public final class SleepWindow {
  /** Guarda os minutos até o desligamento e a duração total do descanso confirmados. */
  public record Durations(int shutdownInMinutes, int restForMinutes) {}

  /**
   * Exibe o formulário de duração até o desligamento e tempo total de descanso contado desde agora.
   * Valida que o descanso dure mais que a espera até o desligamento.
   */
  public Optional<Durations> show() {
    Dialog<Durations> dialog = new Dialog<>();
    dialog.setTitle("NightGuard · Dormir por");
    dialog.getDialogPane().getStylesheets().add(getClass().getResource("/styles/nightguard.css").toExternalForm());
    Spinner<Integer> delay = new Spinner<>(1, 1440, 20, 1);
    Spinner<Integer> duration = new Spinner<>(2, 10080, 120, 5);
    delay.setEditable(true);
    duration.setEditable(true);
    Label explanation = new Label("Exemplo: desligar em 20 minutos e manter o descanso por 2 horas.");
    explanation.setWrapText(true);
    VBox content = new VBox(12, new Label("Desligar daqui a (minutos)"), delay,
        new Label("Descansar por (minutos, contando a partir de agora)"), duration, explanation);
    content.setPrefWidth(470);
    dialog.getDialogPane().setContent(content);
    dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
      try {
        delay.commitValue();
        duration.commitValue();
        if (duration.getValue() <= delay.getValue()) throw new IllegalArgumentException("O descanso precisa durar mais que o tempo até desligar.");
      } catch (Exception invalid) {
        event.consume();
        new Alert(Alert.AlertType.ERROR, invalid.getMessage()).showAndWait();
      }
    });
    dialog.setResultConverter(button -> button == ButtonType.OK ? new Durations(delay.getValue(), duration.getValue()) : null);
    return dialog.showAndWait();
  }
}
