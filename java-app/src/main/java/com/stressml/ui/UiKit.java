package com.stressml.ui;

import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Small helpers to keep the pages consistent. */
final class UiKit {
    private UiKit() {}

    static VBox card(String title, Label value, String subtitle) {
        Label t = new Label(title); t.getStyleClass().add("card-title");
        value.getStyleClass().add("card-value");
        Label s = new Label(subtitle); s.getStyleClass().add("card-sub");
        VBox box = new VBox(t, value, s); box.getStyleClass().add("card"); box.setPrefWidth(180);
        return box;
    }

    static Label title(String text) {
        Label title = new Label(text);
        title.getStyleClass().add("page-title");
        title.setWrapText(true);
        return title;
    }
}
