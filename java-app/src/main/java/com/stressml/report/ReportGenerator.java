package com.stressml.report;

import com.stressml.model.FeatureWindow;
import com.stressml.db.SessionRepository.Summary;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** Desktop measurements and local calendar summaries. */
public class ReportGenerator {

    public void exportCsv(Path path, String participantCode, List<FeatureWindow> windows, boolean demo) throws IOException {
        String[] columns = {"SnKeyStrokes", "SnChars", "SnSpecialKeys", "SnDirectionKeys",
                "SnErrorKeys", "SnShortcutKeys", "SnSpaces", "CharactersRatio", "ErrorKeyRatio",
                "SnLeftClicked", "SnRightClicked", "SnDoubleClicked", "SnWheel", "SnDragged",
                "SnAppChange"};
        try (PrintWriter pw = new PrintWriter(Files.newBufferedWriter(path))) {
            pw.println(String.join(",", FeatureWindow.CSV_HEADER) + ",is_synthetic,data_source");
            int idx = 0;
            for (FeatureWindow w : windows) {
                java.util.List<String> row = new java.util.ArrayList<>();
                row.add(csv(participantCode));
                row.add(String.valueOf(w.sessionId)); row.add(w.windowStart.toString()); row.add(String.valueOf(idx++));
                java.util.Map<String, Double> measured = w.toSwellFeatureMap();
                for (String column : columns) row.add(measured.containsKey(column) ? f(measured.get(column)) : "");
                row.add(w.stressLabel == null ? "" : String.valueOf(w.stressLabel));
                row.add(demo ? "1" : "0"); row.add(demo ? "SYNTHETIC_DEMO" : "LIVE_DESKTOP");
                pw.println(String.join(",", row));
            }
            if (pw.checkError()) throw new IOException("CSV write failed");
        }
    }

    public String sessionReport(LocalDate first, LocalDate last, List<Summary> rows, boolean demo) {
        StringBuilder out = new StringBuilder();
        if (demo) out.append("Synthetic demo\n");
        out.append("Sessions starting ").append(first);
        if (!first.equals(last)) out.append(" through ").append(last);
        out.append("\n");
        if (rows.isEmpty()) return out.append("No sessions in this period.").toString();

        for (Summary row : rows) {
            out.append(String.format(Locale.ROOT, "%n%tF %<tR    %d windows    %d breaks    Self-report %s%n",
                    row.start(), row.windows(), row.breaks(),
                    row.report() == null ? "—" : switch (row.report()) { case 0 -> "Low"; case 1 -> "Moderate"; case 2 -> "High"; default -> "Legacy"; }));
            if (row.score() == null) out.append("No model result recorded.\n");
            else out.append(String.format(Locale.ROOT, "%s %.2f / 10%n",
                    row.reference() ? "Population reference" : "Mean questionnaire estimate", row.score()));
        }
        return out.toString();
    }

    private static String f(double v) { return String.format(Locale.ROOT, "%.4f", v); }
    private static String csv(String value) { return "\"" + value.replace("\"", "\"\"") + "\""; }
}
