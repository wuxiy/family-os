package com.familyos.journal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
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
public class SuggestionRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<AiSuggestion> rowMapper = (rs, rowNum) -> new AiSuggestion(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("source_summary_id"),
            rs.getObject("for_date", LocalDate.class),
            rs.getString("title"),
            rs.getString("reason"),
            readSteps(rs.getString("steps")),
            rs.getString("suggested_words"),
            rs.getString("status"),
            nullableInteger(rs.getObject("feedback_score")),
            rs.getString("feedback_note"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public SuggestionRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public AiSuggestion save(AiSuggestion suggestion) {
        return suggestion.id() == null ? insert(suggestion) : update(suggestion);
    }

    public Optional<AiSuggestion> findById(Long id) {
        return jdbc.query("SELECT * FROM ai_suggestions WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public Optional<AiSuggestion> findFirstByFamilyIdAndForDateOrderByCreatedAtDesc(Long familyId, LocalDate forDate) {
        return jdbc.query("""
                        SELECT * FROM ai_suggestions
                        WHERE family_id = ? AND for_date = ?
                        ORDER BY created_at DESC
                        LIMIT 1
                        """,
                rowMapper,
                familyId,
                forDate).stream().findFirst();
    }

    public List<AiSuggestion> findBySourceSummaryId(Long sourceSummaryId) {
        return jdbc.query(
                "SELECT * FROM ai_suggestions WHERE source_summary_id = ? ORDER BY created_at ASC",
                rowMapper,
                sourceSummaryId);
    }

    public void deleteBySourceSummaryId(Long sourceSummaryId) {
        jdbc.update("DELETE FROM ai_suggestions WHERE source_summary_id = ?", sourceSummaryId);
    }

    private AiSuggestion insert(AiSuggestion suggestion) {
        String sql = """
                INSERT INTO ai_suggestions (
                  family_id, source_summary_id, for_date, title, reason, steps,
                  suggested_words, status, feedback_score, feedback_note, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, suggestion);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "建议保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    private AiSuggestion update(AiSuggestion suggestion) {
        String sql = """
                UPDATE ai_suggestions SET
                  family_id = ?, source_summary_id = ?, for_date = ?, title = ?, reason = ?,
                  steps = ?, suggested_words = ?, status = ?, feedback_score = ?,
                  feedback_note = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, suggestion);
            ps.setLong(13, suggestion.id());
            return ps;
        });
        return findById(suggestion.id()).orElseThrow();
    }

    private void bind(PreparedStatement ps, AiSuggestion suggestion) throws java.sql.SQLException {
        ps.setLong(1, suggestion.familyId());
        ps.setLong(2, suggestion.sourceSummaryId());
        ps.setObject(3, suggestion.forDate());
        ps.setString(4, suggestion.title());
        ps.setString(5, suggestion.reason());
        ps.setObject(6, jsonb(writeSteps(suggestion.steps())));
        ps.setString(7, suggestion.suggestedWords());
        ps.setString(8, suggestion.status());
        ps.setObject(9, suggestion.feedbackScore());
        ps.setString(10, suggestion.feedbackNote());
        ps.setTimestamp(11, Timestamp.from(suggestion.createdAt()));
        ps.setTimestamp(12, Timestamp.from(suggestion.updatedAt()));
    }

    private String writeSteps(List<String> steps) {
        try {
            return objectMapper.writeValueAsString(steps == null ? List.of() : steps);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "建议步骤序列化失败");
        }
    }

    private List<String> readSteps(String json) {
        try {
            return objectMapper.readValue(json == null ? "[]" : json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "建议步骤解析失败");
        }
    }

    private static Integer nullableInteger(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    private static PGobject jsonb(String value) throws java.sql.SQLException {
        PGobject object = new PGobject();
        object.setType("jsonb");
        object.setValue(value);
        return object;
    }
}
