package com.stressml.ui;

import com.stressml.model.AppCategory;
import com.stressml.model.FeatureWindow;
import com.stressml.util.AppContext;
import javafx.collections.ListChangeListener;
import javafx.scene.chart.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** Behaviour page: typing speed, error rate, mouse activity, application-usage distribution. */
public class BehaviourView extends VBox {
    public BehaviourView(AppContext ctx) {
        getStyleClass().add("page");
        getChildren().add(UiKit.title("Behaviour"));
        GridPane grid = new GridPane(); grid.setHgap(0); grid.setVgap(14);
        grid.add(line(ctx, "Typing speed (WPM)", w -> w.typingSpeedWpm), 0, 0);
        grid.add(line(ctx, "Correction fraction", w -> w.errorRate), 1, 0);
        grid.add(line(ctx, "Mouse speed (px/s)", w -> w.mouseSpeedPxS), 0, 1);
        grid.add(line(ctx, "App switches per minute", w -> w.appSwitchRate), 1, 1);
        for (int i = 0; i < 2; i++) {
            var column = new javafx.scene.layout.ColumnConstraints();
            column.setPercentWidth(50);
            grid.getColumnConstraints().add(column);
        }
        getChildren().addAll(new javafx.scene.control.Label("Last 120 completed windows"), grid);

        PieChart pie = new PieChart(); pie.setTitle("Dominant category by window"); pie.setPrefHeight(260);
        Map<AppCategory, PieChart.Data> counts = new EnumMap<>(AppCategory.class);
        pie.setAnimated(false);
        ctx.sessionWindows.addListener((ListChangeListener<FeatureWindow>) change -> {
            while (change.next()) {
                if (change.wasRemoved()) {
                    counts.clear();
                    pie.getData().clear();
                }
                for (FeatureWindow window : change.getAddedSubList()) {
                    var slice = counts.computeIfAbsent(window.activeAppCategory, category -> {
                        var item = new PieChart.Data(category.name(), 0);
                        pie.getData().add(item);
                        return item;
                    });
                    slice.setPieValue(slice.getPieValue() + 1);
                }
            }
        });
        getChildren().add(pie);
    }

    private LineChart<Number, Number> line(AppContext ctx, String title, ToDoubleFunction<FeatureWindow> f) {
        NumberAxis x = new NumberAxis(), y = new NumberAxis(); x.setLabel("Window");
        LineChart<Number, Number> chart = new LineChart<>(x, y); chart.setTitle(title); chart.setLegendVisible(false); chart.setAnimated(false); chart.setCreateSymbols(true); chart.setMinWidth(0); chart.setPrefSize(440, 220);
        XYChart.Series<Number, Number> s = new XYChart.Series<>(); chart.getData().add(s);
        ctx.sessionWindows.addListener((ListChangeListener<FeatureWindow>) change -> {
            int n = ctx.sessionWindows.size();
            if (n == 0) {
                s.getData().clear();
                return;
            }
            if (s.getData().size() == 120) s.getData().remove(0);
            s.getData().add(new XYChart.Data<>(n, f.applyAsDouble(ctx.sessionWindows.get(n - 1))));
        });
        x.setForceZeroInRange(false);
        return chart;
    }
}
