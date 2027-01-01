package com.stressml.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

/** Explicit consent screen shown before any real monitoring starts. */
public final class ConsentDialog {
    private ConsentDialog() {}

    public static boolean requestConsent(Stage owner) {
        return createDialog(owner).showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    static Alert createDialog(Stage owner) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        if (owner != null && owner.getScene() != null) a.initOwner(owner);
        a.setTitle("Consent to behavioural monitoring");
        a.setHeaderText("This research tool records behavioural METADATA only");
        a.setContentText("""
                Collected: typing timing/counts, mouse movement geometry, application CATEGORY, work/idle durations.
                NOT collected: typed text, passwords, messages, window titles, screenshots, clipboard.
                The configured database stores your sessions, self-reports and results. Settings deletes the current participant record.
                The desktop sends aggregate features and recent score summaries to the configured prediction service.
                With tray support, closing the window keeps monitoring active. Use Pause or Quit to stop collection.
                This tool is for behavioural research. Desktop predictions lack clinical validation.

                Do you consent to start monitoring?""");
        a.getButtonTypes().setAll(ButtonType.YES, ButtonType.NO);
        return a;
    }
}
