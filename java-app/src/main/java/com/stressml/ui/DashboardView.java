package com.stressml.ui;

import com.stressml.model.FeatureWindow;
import com.stressml.util.AppContext;
import javafx.collections.ListChangeListener;
import javafx.scene.chart.*;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Locale;

public class DashboardView extends VBox {
    public DashboardView(AppContext ctx) {
        getStyleClass().add("page");
        Label count = new Label();
        count.getStyleClass().add("card-sub");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(12, UiKit.title("Current session"), spacer, count);
        header.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Label keys = new Label(), clicks = new Label(), switches = new Label();
        FlowPane metrics = new FlowPane(12, 10,
                UiKit.card("Keystrokes", keys, "per minute"),
                UiKit.card("Mouse clicks", clicks, "per minute"),
                UiKit.card("App switches", switches, "per minute"));

        var duration = new Label("—");
        metrics.getChildren().add(UiKit.card("Session time", duration, "at last window"));

        NumberAxis x = new NumberAxis(), y = new NumberAxis();
        x.setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override public String toString(Number number) {
                double value = number.doubleValue();
                return Math.rint(value) == value ? Integer.toString(number.intValue()) : "";
            }
            @Override public Number fromString(String label) { return Integer.valueOf(label); }
        });
        x.setTickUnit(1);
        x.setAutoRanging(false);
        x.setLowerBound(0.8);
        x.setUpperBound(5);
        x.setMinorTickVisible(false);
        y.setForceZeroInRange(true);
        y.setMinorTickVisible(false);
        LineChart<Number, Number> chart = new LineChart<>(x, y);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setMinWidth(0);
        chart.setPrefHeight(170);
        var series = new XYChart.Series<Number, Number>();
        chart.getData().add(series);
        Label empty = new Label("Waiting for the first complete window");
        empty.getStyleClass().add("card-sub");
        empty.visibleProperty().bind(javafx.beans.binding.Bindings.isEmpty(ctx.sessionWindows));
        VBox trace = new VBox(4, new Label("Keystrokes per minute   /   Last 30 windows"), new StackPane(chart, empty));
        trace.getStyleClass().add("card");
        javafx.scene.layout.VBox.setVgrow(trace, Priority.ALWAYS);
        VBox.setVgrow(trace.getChildren().get(1), Priority.ALWAYS);
        chart.setMinHeight(130);
        x.setForceZeroInRange(false);

        Runnable update = () -> {
            if (ctx.sessionWindows.isEmpty()) {
                series.getData().clear();
                x.setLowerBound(0.8);
                x.setUpperBound(5);
                keys.setText("—");
                clicks.setText("—");
                switches.setText("—");
                count.setText("No windows yet");
                duration.setText("—");
                return;
            }
            int n = ctx.sessionWindows.size();
            FeatureWindow w = ctx.sessionWindows.get(n - 1);
            count.setText(n + (n == 1 ? " completed window" : " completed windows"));
            var elapsed = ctx.sessionDuration();
            duration.setText(elapsed.toHours() == 0
                    ? String.format(Locale.ROOT, "%d m %02d s", elapsed.toMinutes(), elapsed.toSecondsPart())
                    : String.format(Locale.ROOT, "%d h %02d m", elapsed.toHours(), elapsed.toMinutesPart()));
            keys.setText(rate(w.keystrokesPerMin));
            clicks.setText(rate(w.clickRate));
            switches.setText(rate(w.appSwitchRate));
            if (series.getData().size() == 30) series.getData().remove(0);
            series.getData().add(new XYChart.Data<>(n, w.keystrokesPerMin));
            x.setLowerBound(Math.max(1, n - 29) - 0.2);
            x.setUpperBound(Math.max(5, n) + 0.2);
            x.setTickUnit(n > 12 ? 5 : 1);
        };
        ctx.sessionWindows.addListener((ListChangeListener<FeatureWindow>) change -> update.run());
        update.run();

        Label model = new Label();
        model.setWrapText(true);
        model.getStyleClass().add("model-note");
        model.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(() -> {
            var p = ctx.latestPrediction.get();
            if (!Double.isFinite(p.stressScore)) return "No model result for the current window.";
            if ("reference_baseline".equals(p.predictionKind))
                return String.format(Locale.ROOT, "Population reference   %.2f / 10     •     %s from the training group, independent of this session.", p.stressScore,
                        "DummyMedian".equals(p.modelName) ? "Median" : "Mean");
            return String.format(Locale.ROOT, "Research estimate   %.2f / 10     •     %d windows", p.stressScore, p.observationWindows);
        }, ctx.latestPrediction));

        Label feedback = new Label();
        feedback.setWrapText(true);
        FlowPane actions = new FlowPane(8, 8, new Label("How stressed do you feel?"));
        List<String> levels = List.of("Low", "Moderate", "High");
        for (String level : levels) {
            Button button = new Button(level);
            button.setOnAction(event -> feedback.setText(ctx.submitSelfReport(levels.indexOf(level))
                    ? "Saved · " + level : "Could not save report"));
            actions.getChildren().add(button);
        }
        Button pause = new Button("I took a break");
        pause.getStyleClass().add("primary");
        pause.setOnAction(event -> feedback.setText(ctx.recordBreak() ? "Break saved" : "Could not save break"));
        Label breaks = new Label();
        breaks.textProperty().bind(ctx.sessionBreaks.asString("Breaks recorded   %d"));
        actions.getChildren().addAll(feedback, pause, breaks);
        ctx.sessionWindows.addListener((ListChangeListener<FeatureWindow>) change -> {
            if (ctx.sessionWindows.isEmpty()) feedback.setText("");
        });
        getChildren().addAll(header, metrics, trace, model, actions);
    }

    private static String rate(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
