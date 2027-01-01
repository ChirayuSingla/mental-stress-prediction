package com.stressml.ui;

import com.stressml.util.AppContext;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

/** Settings: monitoring on/off, privacy summary, calibration status, data deletion, break preferences. */
public class SettingsView extends VBox {
    public SettingsView(AppContext ctx) {
        getStyleClass().add("page");
        getChildren().add(UiKit.title("Settings"));

        CheckBox monitor = new CheckBox("Monitoring active"); monitor.setSelected(ctx.monitoringActive.get());
        ctx.monitoringActive.addListener((o, old, active) -> monitor.setSelected(active));
        monitor.setOnAction(e -> {
            ctx.setMonitoring(monitor.isSelected());
            monitor.setSelected(ctx.monitoringActive.get());
        });
        VBox monCard = new VBox(6, new Label("Monitoring"), monitor, new Label("Mode: " + (ctx.isDemoMode() ? "DEMO (synthetic data)" : "REAL-DATA (live behavioural metadata)")));
        monCard.getStyleClass().add("card");

        Label privacy = new Label("""
                The local database stores interaction summaries, session details, predictions and any self-reports.
                Typed text, clipboard contents, window titles and screenshots are excluded.
                The configured prediction service receives aggregate measurements and recent score summaries.""");
        privacy.setWrapText(true); VBox privCard = new VBox(6, new Label("Privacy"), privacy); privCard.getStyleClass().add("card");

        Label calib = new Label(); calib.textProperty().bind(ctx.calibrationStatus);
        VBox calibCard = new VBox(6, new Label("Personal baseline calibration"), calib); calibCard.getStyleClass().add("card");

        Label bgInfo = new Label("""
                Background operation
                Closing the window hides the session when the tray icon is available. Use Quit to stop monitoring.
                Monitoring follows the pause control while the window is hidden.
                Use the button below or right-click the system tray icon to completely quit the application.""");
        bgInfo.setWrapText(true);
        Button quitBtn = new Button("Quit & Exit Application");
        quitBtn.getStyleClass().add("danger");
        quitBtn.setOnAction(e -> {
            ctx.shutdown();
            System.exit(0);
        });
        VBox bgCard = new VBox(8, new Label("Background Operation & System Tray"), bgInfo, quitBtn);
        bgCard.getStyleClass().add("card");

        Button delete = new Button("Delete participant records"); delete.getStyleClass().add("danger");
        delete.setOnAction(e -> {
            Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Delete this participant’s database records permanently? Copies exported to files must be removed separately.", ButtonType.YES, ButtonType.NO);
            if (a.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) ctx.deleteAllData();
        });
        VBox delCard = new VBox(6, new Label("Data deletion"), delete); delCard.getStyleClass().add("card");
        getChildren().addAll(monCard, bgCard, privCard, calibCard, delCard);
    }
}
