package com.stressml.report;
import com.stressml.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ReportGeneratorTest {
    @TempDir Path temp;
    @Test void csvHeadersAndOrdinalLabelsMatchMeasuredRows() throws Exception {
        FeatureWindow w=new FeatureWindow(); w.windowStart=LocalDateTime.now(); w.sessionId=1;
        w.snChars=7; w.stressLabel=2;
        Path out=temp.resolve("features.csv");
        new ReportGenerator().exportCsv(out,"P001",List.of(w),false);
        var lines=Files.readAllLines(out);
        String[] header=lines.get(0).split(","), values=lines.get(1).split(",",-1);
        assertEquals(header.length,values.length);
        assertEquals("self_report_ordinal3",header[header.length-3]);
        assertEquals("2",values[values.length-3]);
        assertEquals("LIVE_DESKTOP",values[values.length-1]);
        assertFalse(lines.get(0).contains("SnMouseDistance"));
        assertFalse(Arrays.asList(header).contains("stress"));
    }
    @Test void reportsUseCalendarBoundariesAndSeparateDemoFromLive() throws Exception {
        var day = java.time.LocalDate.of(2026, 10, 18);
        try (var db = new com.stressml.db.DatabaseManager(com.stressml.config.AppConfig.load())) {
            db.initialiseSchemaIfEmbedded();
            var repo = new com.stressml.db.SessionRepository(db);
            int user = new com.stressml.db.UserRepository(db).findOrCreate("REPORT_TEST");
            try (var connection = db.connection();
                 var insert = connection.prepareStatement("INSERT INTO sessions(user_id, started_at, is_demo) VALUES (?,?,?)")) {
                for (int offset = -7; offset <= 22; offset++) {
                    insert.setInt(1, user);
                    insert.setObject(2, day.plusDays(Math.min(0, offset)).atStartOfDay());
                    insert.setBoolean(3, offset == 22);
                    insert.executeUpdate();
                }
            }
            assertEquals(22, repo.summaries(user, false, day, day).size());
            assertEquals(1, repo.summaries(user, true, day, day).size());
            var week = repo.summaries(user, false, day.minusDays(6), day);
            assertEquals(28, week.size());
            assertTrue(new ReportGenerator().sessionReport(day.minusDays(6), day, week, false)
                    .contains("No model result recorded"));
        }
    }
}
