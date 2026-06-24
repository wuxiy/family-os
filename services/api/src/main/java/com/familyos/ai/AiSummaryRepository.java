package com.familyos.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Optional;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class AiSummaryRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<AiSummary> rowMapper = (rs, rowNum) -> new AiSummary(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getObject("journal_date", LocalDate.class),
            readOutput(rs.getString("summary_json")),
            rs.getString("model_provider"),
            rs.getString("model_name"),
            rs.getString("prompt_version"),
            rs.getBoolean("stale"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public AiSummaryRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public AiSummary save(AiSummary summary) {
        return summary.id() == null ? insert(summary) : update(summary);
    }

    public Optional<AiSummary> findById(Long id) {
        return jdbc.query("SELECT * FROM ai_summaries WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public Optional<AiSummary> findByFamilyIdAndJournalDate(Long familyId, LocalDate date) {
        return jdbc.query(
                "SELECT * FROM ai_summaries WHERE family_id = ? AND journal_date = ?",
                rowMapper,
                familyId,
                date).stream().findFirst();
    }

    public void deleteById(Long id) {
        jdbc.update("DELETE FROM ai_summaries WHERE id = ?", id);
    }

    public String writeOutput(DailySummaryOutput output) {
        try {
            return objectMapper.writeValueAsString(output);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "序列化总结失败");
        }
    }

    private DailySummaryOutput readOutput(String json) {
        try {
            return objectMapper.readValue(json, DailySummaryOutput.class);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "总结内容解析失败");
        }
    }

    private AiSummary insert(AiSummary summary) {
        String sql = """
                INSERT INTO ai_summaries (
                  family_id, journal_date, summary_json, model_provider, model_name,
                  prompt_version, stale, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, summary);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "AI 总结保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    private AiSummary update(AiSummary summary) {
        String sql = """
                UPDATE ai_summaries SET
                  family_id = ?, journal_date = ?, summary_json = ?, model_provider = ?,
                  model_name = ?, prompt_version = ?, stale = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, summary);
            ps.setLong(10, summary.id());
            return ps;
        });
        return findById(summary.id()).orElseThrow();
    }

    private void bind(PreparedStatement ps, AiSummary summary) throws java.sql.SQLException {
        ps.setLong(1, summary.familyId());
        ps.setObject(2, summary.journalDate());
        ps.setObject(3, jsonb(writeOutput(summary.output())));
        ps.setString(4, summary.modelProvider());
        ps.setString(5, summary.modelName());
        ps.setString(6, summary.promptVersion());
        ps.setBoolean(7, summary.stale());
        ps.setTimestamp(8, Timestamp.from(summary.createdAt()));
        ps.setTimestamp(9, Timestamp.from(summary.updatedAt()));
    }

    private static PGobject jsonb(String value) throws java.sql.SQLException {
        PGobject object = new PGobject();
        object.setType("jsonb");
        object.setValue(value);
        return object;
    }
}
