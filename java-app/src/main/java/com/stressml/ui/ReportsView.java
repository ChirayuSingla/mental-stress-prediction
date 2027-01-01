package com.stressml.ui;

import com.stressml.report.ReportGenerator;
import com.stressml.util.AppContext;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDate;

/** Reports page: daily/weekly text reports and desktop CSV export. */
public class ReportsView extends VBox {
    public ReportsView(AppContext ctx) {
        getStyleClass().add("page");
        getChildren().add(UiKit.title("Reports"));
        ReportGenerator gen = new ReportGenerator();
        TextArea out = new TextArea();
        out.setEditable(false);
        out.setWrapText(true);
        out.setPrefHeight(360);
        Button daily = new Button("Daily report"), weekly = new Button("Last 7 days"), csv = new Button("Export measured features (CSV)");
        daily.getStyleClass().add("primary");
        daily.setOnAction(e -> run(out, () -> report(ctx, gen, 1)));
        weekly.setOnAction(e -> run(out, () -> report(ctx, gen, 7)));
        out.setPromptText("Choose a period to see sessions and self-reports.");
        csv.setOnAction(e -> {
            FileChooser fc = new FileChooser(); fc.setInitialFileName((ctx.isDemoMode() ? "demo_" : "") + "behaviour_export.csv");
            File f = fc.showSaveDialog(getScene().getWindow());
            if (f != null) run(out, () -> {
                var measured = ctx.features.byUser(ctx.userId(), ctx.isDemoMode());
                gen.exportCsv(f.toPath(), ctx.config.participantCode(), measured, ctx.isDemoMode());
                return "Exported " + measured.size() + " windows to " + f;
            });
        });
        getChildren().addAll(new FlowPane(10, 10, daily, weekly, csv), out);
    }

    private static String report(AppContext ctx, ReportGenerator gen, int days) throws java.sql.SQLException {
        LocalDate today = LocalDate.now();
        LocalDate first = today.minusDays(days - 1L);
        var rows = ctx.sessions.summaries(ctx.userId(), ctx.isDemoMode(), first, today);
        return gen.sessionReport(first, today, rows, ctx.isDemoMode());
    }

    private interface Task { String run() throws java.io.IOException, java.sql.SQLException; }
    private static void run(TextArea out, Task task) {
        try {
            out.setText(task.run());
        } catch (java.sql.SQLException e) {
            out.setText("Could not read the local database. Check the connection and retry.");
        } catch (java.io.IOException e) {
            out.setText("Export failed. Check the destination and available disk space.");
        }
    }
}
