package nightguard.ui;

import java.util.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import nightguard.config.Settings;

/** Janela para configurar avisos, espera inicial e modo de desligamento. */
public final class SettingsWindow {
  /** Agrupa as opções avançadas confirmadas pelo usuário. */
  public record Advanced(int grace, boolean warnings, boolean force) {}

  /** Apresenta as opções e retorna os novos valores somente após confirmação. */
  public Optional<Advanced> show(Settings settings) {
    Dialog<Advanced> dialog = new Dialog<>();
    dialog.setTitle("NightGuard · Configurações padrão");
    dialog
        .getDialogPane()
        .getStylesheets()
        .add(getClass().getResource("/styles/nightguard.css").toExternalForm());
    Spinner<Integer> grace = new Spinner<>(0, 3600, settings.bootGraceSeconds(), 1);
    grace.setEditable(true);
    CheckBox warnings = new CheckBox("Avisos em 20, 10 e 5 minutos e 30 segundos");
    warnings.setSelected(settings.warnings());
    ComboBox<String> mode = new ComboBox<>();
    mode.getItems().addAll("Desligar normalmente (recomendado)", "Desligar imediatamente");
    mode.getSelectionModel().select(settings.force() ? 1 : 0);
    Label risk =
        new Label(
            "Normal respeita aplicativos e dispositivos que pedem tempo para fechar. Imediato ignora"
                + " esses pedidos, mas ainda sincroniza e desmonta os discos pelo systemd."
                + " Nenhum modo usa poweroff --force.");
    risk.setWrapText(true);
    VBox box =
        new VBox(
            16,
            new Label("Espera ao entrar no período bloqueado (segundos)"),
            grace,
            warnings,
            new Label("Modo de desligamento"),
            mode,
            risk,
            new Label("0 = imediato · 30 = padrão · 60 = 1 min · 120 = 2 min"));
    box.setPrefWidth(520);
    dialog.getDialogPane().setContent(box);
    dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    dialog
        .getDialogPane()
        .lookupButton(ButtonType.OK)
        .addEventFilter(
            javafx.event.ActionEvent.ACTION,
            event -> {
              try {
                grace.commitValue();
              } catch (Exception error) {
                event.consume();
                new Alert(Alert.AlertType.ERROR, "Informe um número de 0 a 3600.").showAndWait();
              }
            });
    dialog.setResultConverter(
        button ->
            button == ButtonType.OK
                ? new Advanced(grace.getValue(), warnings.isSelected(), mode.getSelectionModel().getSelectedIndex() == 1)
                : null);
    return dialog.showAndWait();
  }
}
