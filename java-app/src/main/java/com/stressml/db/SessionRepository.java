package com.stressml.db;

import com.stressml.model.Session;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class SessionRepository {
    private final DatabaseManager db;
    public SessionRepository(DatabaseManager db) { this.db = db; }

    public int start(int userId, boolean calibration, boolean demo) throws SQLException {
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO sessions (user_id, started_at, is_calibration, is_demo) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId); ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            ps.setBoolean(3, calibration); ps.setBoolean(4, demo); ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getInt(1); }
        }
    }

    public void end(int sessionId, int breakCount, Integer selfReport, String instrument) throws SQLException {
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(
                "UPDATE sessions SET ended_at=?, break_count=?, self_report_stress=COALESCE(?,self_report_stress), self_report_instrument=COALESCE(?,self_report_instrument) WHERE session_id=?")) {
            ps.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now())); ps.setInt(2, breakCount);
            if (selfReport == null) ps.setNull(3, Types.TINYINT); else ps.setInt(3, selfReport);
            ps.setString(4, instrument); ps.setInt(5, sessionId); ps.executeUpdate();
        }
    }

    public void recordBreak(int sessionId) throws SQLException {
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(
                "UPDATE sessions SET break_count=break_count+1 WHERE session_id=? AND ended_at IS NULL")) {
            ps.setInt(1, sessionId);
            if (ps.executeUpdate() != 1) throw new SQLException("No open session");
        }
    }

    public int countCompleted(int userId) throws SQLException {
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM sessions WHERE user_id=? AND ended_at IS NOT NULL")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    public void saveSelfReport(int sessionId, int score, String instrument) throws SQLException {
        saveSelfReport(sessionId, score, instrument, 0);
    }

    public void saveSelfReport(int sessionId, int score, String instrument, long featureId) throws SQLException {
        try (Connection c = db.connection()) {
            c.setAutoCommit(false);
            try (PreparedStatement session = c.prepareStatement(
                    "UPDATE sessions SET self_report_stress=?, self_report_instrument=? WHERE session_id=?")) {
                session.setInt(1, score);
                session.setString(2, instrument);
                session.setInt(3, sessionId);
                if (session.executeUpdate() != 1) throw new SQLException("Unknown session");
                if (featureId > 0) FeatureRepository.saveOrdinalSelfReport(c, featureId, sessionId, score);
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public record Summary(int id, LocalDateTime start, int breaks, Integer report, int windows,
                          Double score, boolean reference) {}

    /** Attribute overnight sessions to their local start date. Include sessions without inference. */
    public List<Summary> summaries(int userId, boolean demo, LocalDate first, LocalDate last) throws SQLException {
        String sql = """
                SELECT s.session_id, s.started_at, s.break_count, s.self_report_stress,
                       COUNT(DISTINCT f.feature_id),
                       AVG(CASE WHEN p.model_name LIKE '%:Dummy%' THEN NULL ELSE p.stress_score END),
                       AVG(CASE WHEN p.model_name LIKE '%:Dummy%' THEN p.stress_score END)
                FROM sessions s
                LEFT JOIN behavior_features f ON f.session_id=s.session_id
                LEFT JOIN predictions p ON p.feature_id=f.feature_id AND p.model_name LIKE ?
                WHERE s.user_id=? AND s.is_demo=? AND s.started_at>=? AND s.started_at<?
                GROUP BY s.session_id, s.started_at, s.break_count, s.self_report_stress
                ORDER BY s.started_at, s.session_id
                """;
        List<Summary> rows = new ArrayList<>();
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, demo ? "DEMO3:%" : "SWELL3:%");
            ps.setInt(2, userId);
            ps.setBoolean(3, demo);
            ps.setTimestamp(4, Timestamp.valueOf(first.atStartOfDay()));
            ps.setTimestamp(5, Timestamp.valueOf(last.plusDays(1).atStartOfDay()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Double individual = rs.getObject(6, Double.class);
                    Double reference = rs.getObject(7, Double.class);
                    rows.add(new Summary(rs.getInt(1), rs.getTimestamp(2).toLocalDateTime(), rs.getInt(3),
                            rs.getObject(4, Integer.class), rs.getInt(5), individual != null ? individual : reference, individual == null && reference != null));
                }
            }
        }
        return rows;
    }

    public List<Session> recent(int userId, int limit) throws SQLException {
        return recent(userId, limit, null);
    }

    public List<Session> recent(int userId, int limit, Boolean demo) throws SQLException {
        List<Session> out = new ArrayList<>();
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(
                "SELECT session_id, user_id, started_at, ended_at, is_calibration, is_demo, break_count, self_report_stress " +
                "FROM sessions WHERE user_id=?" + (demo == null ? "" : " AND is_demo=?") +
                " ORDER BY started_at DESC, session_id DESC LIMIT ?")) {
            ps.setInt(1, userId);
            if (demo != null) ps.setBoolean(2, demo);
            ps.setInt(demo == null ? 2 : 3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Session s = new Session();
                    s.id = rs.getInt(1); s.userId = rs.getInt(2);
                    s.startedAt = rs.getTimestamp(3).toLocalDateTime();
                    Timestamp e = rs.getTimestamp(4); s.endedAt = e == null ? null : e.toLocalDateTime();
                    s.calibration = rs.getBoolean(5); s.demo = rs.getBoolean(6); s.breakCount = rs.getInt(7);
                    int sr = rs.getInt(8); s.selfReportStress = rs.wasNull() ? null : sr;
                    out.add(s);
                }
            }
        }
        return out;
    }
}
