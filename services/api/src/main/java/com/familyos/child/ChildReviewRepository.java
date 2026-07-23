package com.familyos.child;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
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
public class ChildReviewRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<ChildRuleReview> rowMapper = (rs, rowNum) -> new ChildRuleReview(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("topic_id"),
            rs.getObject("review_date", LocalDate.class),
            longList(rs.getArray("source_entry_ids")),
            rs.getString("summary"),
            stringJsonList(rs.getString("possible_reasons")),
            stringJsonList(rs.getString("what_worked")),
            stringJsonList(rs.getString("what_to_adjust")),
            rs.getString("tomorrow_action_title"),
            stringJsonList(rs.getString("tomorrow_action_steps")),
            nullableLong(rs.getObject("experiment_id")),
            rs.getString("decision"),
            rs.getString("decision_reason"),
            nullableLong(rs.getObject("playbook_id")),
            rs.getString("playbook_update_summary"),
            nullableLong(rs.getObject("task_id")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildReviewRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public ChildRuleReview insert(ChildRuleReview review) {
        String sql = """
                INSERT INTO child_rule_reviews (
                  family_id, topic_id, review_date, source_entry_ids, summary, possible_reasons,
                  what_worked, what_to_adjust, tomorrow_action_title, tomorrow_action_steps,
                  experiment_id, decision, decision_reason, playbook_id, playbook_update_summary,
                  task_id, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, review);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则复盘保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public ChildRuleReview update(ChildRuleReview review) {
        String sql = """
                UPDATE child_rule_reviews SET
                  family_id = ?, topic_id = ?, review_date = ?, source_entry_ids = ?, summary = ?,
                  possible_reasons = ?, what_worked = ?, what_to_adjust = ?,
                  tomorrow_action_title = ?, tomorrow_action_steps = ?, experiment_id = ?,
                  decision = ?, decision_reason = ?, playbook_id = ?, playbook_update_summary = ?,
                  task_id = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, review);
            ps.setLong(19, review.id());
            return ps;
        });
        return findById(review.id()).orElseThrow();
    }

    public Optional<ChildRuleReview> findById(Long id) {
        return jdbc.query("SELECT * FROM child_rule_reviews WHERE id = ?", rowMapper, id).stream().findFirst();
    }

    public Optional<ChildRuleReview> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                "SELECT * FROM child_rule_reviews WHERE id = ? AND family_id = ?",
                rowMapper,
                id,
                familyId).stream().findFirst();
    }

    public Optional<ChildRuleReview> findLatestByTopic(Long familyId, Long topicId) {
        return jdbc.query("""
                        SELECT * FROM child_rule_reviews
                        WHERE family_id = ? AND topic_id = ?
                        ORDER BY review_date DESC, created_at DESC
                        LIMIT 1
                        """,
                rowMapper,
                familyId,
                topicId).stream().findFirst();
    }

    public Optional<ChildRuleReview> findLatestByFamily(Long familyId) {
        return jdbc.query("""
                        SELECT * FROM child_rule_reviews
                        WHERE family_id = ?
                        ORDER BY review_date DESC, created_at DESC
                        LIMIT 1
                        """,
                rowMapper,
                familyId).stream().findFirst();
    }

    public List<ChildRuleReview> findRecentByTopic(Long familyId, Long topicId, LocalDate fromInclusive, LocalDate toInclusive) {
        return jdbc.query("""
                        SELECT * FROM child_rule_reviews
                        WHERE family_id = ? AND topic_id = ? AND review_date >= ? AND review_date <= ?
                        ORDER BY review_date DESC, created_at DESC
                        """,
                rowMapper,
                familyId,
                topicId,
                fromInclusive,
                toInclusive);
    }

    public List<ChildRuleReview> findRecentByFamily(Long familyId, int limit) {
        return jdbc.query("""
                        SELECT * FROM child_rule_reviews
                        WHERE family_id = ?
                        ORDER BY review_date DESC, created_at DESC
                        LIMIT ?
                        """, rowMapper, familyId, limit);
    }

    public void attachTask(Long familyId, Long reviewId, Long taskId) {
        jdbc.update("""
                        UPDATE child_rule_reviews
                        SET task_id = ?, updated_at = now()
                        WHERE id = ? AND family_id = ?
                        """,
                taskId,
                reviewId,
                familyId);
    }

    private void bind(PreparedStatement ps, ChildRuleReview review) throws java.sql.SQLException {
        ps.setLong(1, review.familyId());
        ps.setLong(2, review.topicId());
        ps.setObject(3, review.reviewDate());
        ps.setArray(4, ps.getConnection().createArrayOf("bigint", review.sourceEntryIds().toArray()));
        ps.setString(5, review.summary());
        ps.setObject(6, jsonb(writeList(review.possibleReasons())));
        ps.setObject(7, jsonb(writeList(review.whatWorked())));
        ps.setObject(8, jsonb(writeList(review.whatToAdjust())));
        ps.setString(9, review.tomorrowActionTitle());
        ps.setObject(10, jsonb(writeList(review.tomorrowActionSteps())));
        ps.setObject(11, review.experimentId());
        ps.setString(12, review.decision());
        ps.setString(13, review.decisionReason());
        ps.setObject(14, review.playbookId());
        ps.setString(15, review.playbookUpdateSummary());
        ps.setObject(16, review.taskId());
        ps.setTimestamp(17, Timestamp.from(review.createdAt()));
        ps.setTimestamp(18, Timestamp.from(review.updatedAt()));
    }

    private String writeList(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则复盘序列化失败");
        }
    }

    private List<String> stringJsonList(String json) {
        try {
            return objectMapper.readValue(json == null ? "[]" : json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则复盘解析失败");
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
            return Arrays.stream(values).map(v -> ((Number) v).longValue()).toList();
        }
        return List.of();
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
