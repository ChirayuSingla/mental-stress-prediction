package com.stressml.ui;

import com.stressml.util.AppContext;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Sidebar navigation + content area + persistent status/DEMO banner. */
public class MainLayout extends BorderPane {
    private final Map<String, Supplier<Node>> pages = new LinkedHashMap<>();
    private final VBox sidebar = new VBox();

    public MainLayout(AppContext ctx) {
        // Live pages subscribe to session properties. Reuse them across navigation.
        DashboardView dashboard = new DashboardView(ctx);
        BehaviourView behaviour = new BehaviourView(ctx);
        ExplanationView explanation = new ExplanationView(ctx);
        pages.put("Session", () -> dashboard);
        pages.put("Behaviour", () -> behaviour);
        pages.put("History", () -> new HistoryView(ctx));
        pages.put("Explanation", () -> explanation);
        pages.put("Reports", () -> new ReportsView(ctx));
        SettingsView settings = new SettingsView(ctx);
        pages.put("Settings", () -> settings);

        sidebar.getStyleClass().add("sidebar");
        Label brand = new Label("SWELL Log"); brand.getStyleClass().add("brand");
        sidebar.getChildren().add(brand);
        pages.forEach((name, supplier) -> {
            Button b = new Button(name);
            b.setOnAction(e -> {
                if (b.getStyleClass().contains("active") && !"History".equals(name)) return;
                setPage(supplier.get());
                sidebar.getChildren().forEach(n -> n.getStyleClass().remove("active"));
                b.getStyleClass().add("active");
            });
            sidebar.getChildren().add(b);
        });
        Region spacer = new Region(); VBox.setVgrow(spacer, Priority.ALWAYS);
        Label disclaimer = new Label("Behavioural research tool.\nNot a medical diagnosis."); disclaimer.getStyleClass().add("disclaimer"); disclaimer.setWrapText(true);
        sidebar.getChildren().addAll(spacer, disclaimer);
        setLeft(sidebar);

        HBox top = new HBox(16); top.setPadding(new Insets(8, 16, 8, 16)); top.getStyleClass().add("top-bar");
        if (ctx.isDemoMode()) {
            Label demo = new Label("Synthetic demo");
            demo.getStyleClass().add("demo-banner");
            top.getChildren().add(demo);
        }
        Label mon = new Label();
        mon.textProperty().bind(ctx.monitoringActive.map(active ->
                active ? (ctx.isDemoMode() ? "● Running" : "● Recording") : "● Paused"));
        ctx.monitoringActive.addListener((o, a, b) -> { mon.getStyleClass().setAll("label", b ? "monitor-on" : "monitor-off"); });
        mon.getStyleClass().add(ctx.monitoringActive.get() ? "monitor-on" : "monitor-off");
        Label ml = new Label();
        ml.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(() -> {
            var prediction = ctx.latestPrediction.get();
            if (Double.isFinite(prediction.stressScore) && ctx.monitoringActive.get()
                    && ctx.predictionStatus.get().equals(prediction.stressLabel))
                return "Model connected  /  " + prediction.modelName;
            return ctx.predictionStatus.get();
        }, ctx.predictionStatus, ctx.latestPrediction, ctx.monitoringActive));
        ml.setWrapText(true);
        ml.setPrefWidth(360);
        top.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        ml.setMinWidth(0);
        Button pause = new Button();
        pause.textProperty().bind(ctx.monitoringActive.map(on -> on ? "Pause" : "Resume"));
        pause.setOnAction(event -> ctx.setMonitoring(!ctx.monitoringActive.get()));
        pause.disableProperty().bind(ctx.sessionDeleted);
        Region fill = new Region();
        HBox.setHgrow(fill, Priority.ALWAYS);
        top.getChildren().addAll(mon, ml, fill, pause);
        setTop(top);
        ((Button) sidebar.getChildren().get(1)).fire();
        ctx.sessionDeleted.addListener((state, old, deleted) -> {
            if (deleted) {
                Button quit = new Button("Quit application");
                quit.setOnAction(event -> { ctx.shutdown(); System.exit(0); });
                sidebar.getChildren().setAll(brand, quit);
                setPage(new VBox(16, UiKit.title("Session deleted"), new Label("Restart to begin again.")));
            }
        });
    }

    private void setPage(Node content) {
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setMinWidth(0);
        scroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.getStyleClass().add("content-scroll");
        setCenter(scroll);
    }
}
