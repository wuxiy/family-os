package com.familyos.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class WeeklyReportRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<WeeklyReport> rowMapper = (rs, rowNum) -> new WeeklyReport(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getObject("week_start", LocalDate.class),
            read(rs.getString("stats_json"), WeeklyReportStats.class, "周统计解析失败"),
            rs.getString("narrative_json") == null
                    ? null
                    : read(rs.getString("narrative_json"), WeeklyReportNarrative.class, "周报叙事解析失败"),
            rs.getString("model_provider"),
            rs.getString("model_name"),
            rs.getString("prompt_version"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public WeeklyReportRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public WeeklyReport save(WeeklyReport report) {
        return report.id() == null ? insert(report) : update(report);
    }

    public Optional<WeeklyReport> findById(Long id) {
        return jdbc.query("SELECT * FROM family_weekly_reports WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public Optional<WeeklyReport> findByFamilyIdAndWeekStart(Long familyId, LocalDate weekStart) {
        return jdbc.query(
                "SELECT * FROM family_weekly_reports WHERE family_id = ? AND week_start = ?",
                rowMapper,
                familyId,
                weekStart).stream().findFirst();
    }

    public List<WeeklyReport> findHistory(Long familyId, int limit) {
        return jdbc.query(
                "SELECT * FROM family_weekly_reports WHERE family_id = ? ORDER BY week_start DESC LIMIT ?",
                rowMapper,
                familyId,
                limit);
    }

    public void deleteById(Long id) {
        jdbc.update("DELETE FROM family_weekly_reports WHERE id = ?", id);
    }

    private WeeklyReport insert(WeeklyReport report) {
        String sql = """
                INSERT INTO family_weekly_reports (
                  family_id, week_start, stats_json, narrative_json, model_provider,
                  model_name, prompt_version, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, report);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭周报保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    private WeeklyReport update(WeeklyReport report) {
        String sql = """
                UPDATE family_weekly_reports SET
                  family_id = ?, week_start = ?, stats_json = ?, narrative_json = ?, model_provider = ?,
                  model_name = ?, prompt_version = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, report);
            ps.setLong(10, report.id());
            return ps;
        });
        return findById(report.id()).orElseThrow();
    }

    private void bind(PreparedStatement ps, WeeklyReport report) throws java.sql.SQLException {
        ps.setLong(1, report.familyId());
        ps.setObject(2, report.weekStart());
        ps.setObject(3, jsonb(write(report.stats(), "周统计序列化失败")));
        ps.setObject(4, report.narrative() == null ? null : jsonb(write(report.narrative(), "周报叙事序列化失败")));
        ps.setString(5, report.modelProvider());
        ps.setString(6, report.modelName());
        ps.setString(7, report.promptVersion());
        ps.setTimestamp(8, Timestamp.from(report.createdAt()));
        ps.setTimestamp(9, Timestamp.from(report.updatedAt()));
    }

    private String write(Object value, String errorMessage) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, errorMessage);
        }
    }

    private <T> T read(String json, Class<T> type, String errorMessage) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, errorMessage);
        }
    }

    private static PGobject jsonb(String value) throws java.sql.SQLException {
        PGobject object = new PGobject();
        object.setType("jsonb");
        object.setValue(value);
        return object;
    }
}
