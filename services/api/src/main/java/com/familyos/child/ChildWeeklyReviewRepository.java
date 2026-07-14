package com.familyos.child;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ChildWeeklyReviewRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<ChildWeeklyRuleReview> rowMapper = (rs, rowNum) -> new ChildWeeklyRuleReview(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("topic_id"),
            nullableLong(rs.getObject("playbook_id")),
            nullableInteger(rs.getObject("playbook_version")),
            nullableLong(rs.getObject("experiment_id")),
            nullableInstant(rs.getTimestamp("experiment_updated_at")),
            rs.getObject("week_start", LocalDate.class),
            rs.getObject("week_end", LocalDate.class),
            longList(rs.getArray("source_entry_ids")),
            longList(rs.getArray("source_review_ids")),
            longList(rs.getArray("source_task_ids")),
            readCoverage(rs.getString("evidence_coverage")),
            rs.getString("summary"),
            readList(rs.getString("observed_patterns")),
            readList(rs.getString("what_worked")),
            readList(rs.getString("stuck_points")),
            readList(rs.getString("possible_reasons")),
            rs.getString("decision"),
            rs.getString("decision_reason"),
            rs.getString("next_week_focus"),
            rs.getString("next_action_title"),
            readList(rs.getString("next_action_steps")),
            readOptional(rs.getString("playbook_update_draft"), ChildRulePlaybookRequest.class),
            readOptional(rs.getString("experiment_update_draft"), ChildRuleExperimentRequest.class),
            nullableLong(rs.getObject("task_id")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildWeeklyReviewRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public ChildWeeklyRuleReview insert(ChildWeeklyRuleReview review) {
        String sql = """
                INSERT INTO child_weekly_rule_reviews (
                  family_id, topic_id, playbook_id, playbook_version, experiment_id, experiment_updated_at, week_start, week_end,
                  source_entry_ids, source_review_ids, source_task_ids, evidence_coverage,
                  summary, observed_patterns, what_worked, stuck_points, possible_reasons,
                  decision, decision_reason, next_week_focus, next_action_title, next_action_steps,
                  playbook_update_draft, experiment_update_draft, task_id, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[] {"id"});
            bind(ps, review);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public Optional<ChildWeeklyRuleReview> findById(Long id) {
        return jdbc.query("SELECT * FROM child_weekly_rule_reviews WHERE id = ?", rowMapper, id).stream().findFirst();
    }

    public Optional<ChildWeeklyRuleReview> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                "SELECT * FROM child_weekly_rule_reviews WHERE id = ? AND family_id = ?",
                rowMapper,
                id,
                familyId).stream().findFirst();
    }

    public Optional<ChildWeeklyRuleReview> findByTopicAndWeekStart(Long familyId, Long topicId, LocalDate weekStart) {
        return jdbc.query("""
                        SELECT * FROM child_weekly_rule_reviews
                        WHERE family_id = ? AND topic_id = ? AND week_start = ?
                        """,
                rowMapper,
                familyId,
                topicId,
                weekStart).stream().findFirst();
    }

    public List<ChildWeeklyRuleReview> findRecentByTopic(Long familyId, Long topicId, int limit) {
        return jdbc.query("""
                        SELECT * FROM child_weekly_rule_reviews
                        WHERE family_id = ? AND topic_id = ?
                        ORDER BY week_start DESC
                        LIMIT ?
                        """,
                rowMapper,
                familyId,
                topicId,
                limit);
    }

    public void attachTask(Long familyId, Long reviewId, Long taskId) {
        jdbc.update("""
                        UPDATE child_weekly_rule_reviews
                        SET task_id = ?, updated_at = now()
                        WHERE id = ? AND family_id = ?
                        """,
                taskId,
                reviewId,
                familyId);
    }

    private void bind(PreparedStatement ps, ChildWeeklyRuleReview review) throws java.sql.SQLException {
        ps.setLong(1, review.familyId());
        ps.setLong(2, review.topicId());
        ps.setObject(3, review.playbookId());
        ps.setObject(4, review.playbookVersion());
        ps.setObject(5, review.experimentId());
        ps.setTimestamp(6, review.experimentUpdatedAt() == null ? null : Timestamp.from(review.experimentUpdatedAt()));
        ps.setObject(7, review.weekStart());
        ps.setObject(8, review.weekEnd());
        ps.setArray(9, ps.getConnection().createArrayOf("bigint", review.sourceEntryIds().toArray()));
        ps.setArray(10, ps.getConnection().createArrayOf("bigint", review.sourceReviewIds().toArray()));
        ps.setArray(11, ps.getConnection().createArrayOf("bigint", review.sourceTaskIds().toArray()));
        ps.setObject(12, jsonb(write(review.evidenceCoverage())));
        ps.setString(13, review.summary());
        ps.setObject(14, jsonb(write(review.observedPatterns())));
        ps.setObject(15, jsonb(write(review.whatWorked())));
        ps.setObject(16, jsonb(write(review.stuckPoints())));
        ps.setObject(17, jsonb(write(review.possibleReasons())));
        ps.setString(18, review.decision());
        ps.setString(19, review.decisionReason());
        ps.setString(20, review.nextWeekFocus());
        ps.setString(21, review.nextActionTitle());
        ps.setObject(22, jsonb(write(review.nextActionSteps())));
        ps.setObject(23, review.playbookUpdateDraft() == null ? null : jsonb(write(review.playbookUpdateDraft())));
        ps.setObject(24, review.experimentUpdateDraft() == null ? null : jsonb(write(review.experimentUpdateDraft())));
        ps.setObject(25, review.taskId());
        ps.setTimestamp(26, Timestamp.from(review.createdAt()));
        ps.setTimestamp(27, Timestamp.from(review.updatedAt()));
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘序列化失败");
        }
    }

    private ChildWeeklyEvidenceCoverage readCoverage(String json) {
        return readOptional(json, ChildWeeklyEvidenceCoverage.class);
    }

    private List<String> readList(String json) {
        try {
            return objectMapper.readValue(json == null ? "[]" : json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘解析失败");
        }
    }

    private <T> T readOptional(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘解析失败");
        }
    }

    private static PGobject jsonb(String value) throws java.sql.SQLException {
        PGobject object = new PGobject();
        object.setType("jsonb");
        object.setValue(value);
        return object;
    }

    private static List<Long> longList(Array array) throws java.sql.SQLException {
        if (array == null) {
            return List.of();
        }
        Object raw = array.getArray();
        if (raw instanceof Long[] values) {
            return Arrays.asList(values);
        }
        if (raw instanceof Object[] values) {
            return Arrays.stream(values).map(value -> ((Number) value).longValue()).toList();
        }
        return List.of();
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static Integer nullableInteger(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    private static Instant nullableInstant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
