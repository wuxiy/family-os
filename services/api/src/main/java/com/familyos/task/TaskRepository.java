package com.familyos.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.postgresql.util.PGobject;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class TaskRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<FamilyTask> rowMapper = (rs, rowNum) -> new FamilyTask(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getString("title"),
            rs.getString("description"),
            nullableLong(rs.getObject("assigned_member_id")),
            rs.getObject("due_date", LocalDate.class),
            rs.getObject("due_time", LocalTime.class),
            rs.getString("status"),
            rs.getString("source_type"),
            nullableLong(rs.getObject("source_id")),
            rs.getString("sensitivity_level"),
            nullableInteger(rs.getObject("feedback_score")),
            rs.getString("feedback_note"),
            readOutcomeFeedback(rs.getString("outcome_feedback")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public TaskRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public FamilyTask insert(FamilyTask task) {
        return insert(task, null);
    }

    public FamilyTask insert(FamilyTask task, UUID sourceDraftKey) {
        String sql = """
                INSERT INTO family_tasks (
                  family_id, title, description, assigned_member_id, due_date, due_time,
                  status, source_type, source_id, sensitivity_level, feedback_score,
                  feedback_note, outcome_feedback, created_at, updated_at, source_draft_key
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
                bindMutableFields(ps, task);
                ps.setObject(16, sourceDraftKey);
                return ps;
            }, keyHolder);
        } catch (DuplicateKeyException e) {
            if (sourceDraftKey != null) {
                return findByFamilyIdAndSourceDraftKey(task.familyId(), sourceDraftKey)
                        .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "任务草稿重复确认失败"));
            }
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这条建议已转为任务");
        }
        Number key = keyHolder.getKey();
        if (key == null) {
            if (sourceDraftKey != null) {
                return findByFamilyIdAndSourceDraftKey(task.familyId(), sourceDraftKey)
                        .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "任务草稿重复确认失败"));
            }
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "任务保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public FamilyTask update(FamilyTask task) {
        String sql = """
                UPDATE family_tasks SET
                  family_id = ?, title = ?, description = ?, assigned_member_id = ?,
                  due_date = ?, due_time = ?, status = ?, source_type = ?, source_id = ?,
                  sensitivity_level = ?, feedback_score = ?, feedback_note = ?, outcome_feedback = ?,
                  created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql);
                bindMutableFields(ps, task);
                ps.setLong(16, task.id());
                return ps;
            });
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这条建议已转为任务");
        }
        return findById(task.id()).orElseThrow();
    }

    /**
     * 终态转换专用 compare-and-set：只有仍处于 pending 的行才会被更新。
     * 返回 empty 表示并发竞争中未抢到（或行已被并发改变状态），调用方
     * 需按当前状态裁决（CEND-AUD-003）。
     */
    public Optional<FamilyTask> finishFromPending(FamilyTask task) {
        String sql = """
                UPDATE family_tasks SET
                  family_id = ?, title = ?, description = ?, assigned_member_id = ?,
                  due_date = ?, due_time = ?, status = ?, source_type = ?, source_id = ?,
                  sensitivity_level = ?, feedback_score = ?, feedback_note = ?, outcome_feedback = ?,
                  created_at = ?, updated_at = ?
                WHERE id = ? AND status = 'pending'
                """;
        int rows;
        try {
            rows = jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql);
                bindMutableFields(ps, task);
                ps.setLong(16, task.id());
                return ps;
            });
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这条建议已转为任务");
        }
        if (rows == 0) {
            return Optional.empty();
        }
        return findById(task.id());
    }

    public Optional<FamilyTask> findById(Long id) {
        return jdbc.query("SELECT * FROM family_tasks WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public Optional<FamilyTask> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query("SELECT * FROM family_tasks WHERE id = ? AND family_id = ?", rowMapper, id, familyId)
                .stream()
                .findFirst();
    }

    public Optional<FamilyTask> findByFamilyIdAndSource(Long familyId, String sourceType, Long sourceId) {
        return jdbc.query("""
                        SELECT * FROM family_tasks
                        WHERE family_id = ? AND source_type = ? AND source_id = ?
                        ORDER BY created_at DESC
                        LIMIT 1
                        """,
                rowMapper,
                familyId,
                sourceType,
                sourceId).stream().findFirst();
    }

    public Optional<FamilyTask> findByFamilyIdAndSourceDraftKey(Long familyId, UUID sourceDraftKey) {
        return jdbc.query("""
                        SELECT * FROM family_tasks
                        WHERE family_id = ? AND source_type = 'ai_inbox' AND source_draft_key = ?
                        LIMIT 1
                        """,
                rowMapper,
                familyId,
                sourceDraftKey).stream().findFirst();
    }

    public List<FamilyTask> findByFamilyId(Long familyId, String status, LocalDate date) {
        StringBuilder sql = new StringBuilder("""
                SELECT * FROM family_tasks
                WHERE family_id = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(familyId);
        if (status != null) {
            sql.append(" AND status = ?");
            args.add(status);
        }
        if (date != null) {
            sql.append(" AND due_date = ?");
            args.add(date);
        }
        sql.append("""
                 ORDER BY
                   CASE WHEN status = 'pending' THEN 0 ELSE 1 END,
                   due_date NULLS LAST,
                   due_time NULLS LAST,
                   updated_at DESC
                """);
        return jdbc.query(sql.toString(), rowMapper, args.toArray());
    }

    public List<FamilyTask> findTodayPending(Long familyId, LocalDate today) {
        return jdbc.query("""
                        SELECT * FROM family_tasks
                        WHERE family_id = ? AND status = 'pending' AND due_date = ?
                        ORDER BY due_time NULLS LAST, created_at ASC
                        """,
                rowMapper,
                familyId,
                today);
    }

    public List<FamilyTask> findOverduePending(Long familyId, LocalDate today) {
        return jdbc.query("""
                        SELECT * FROM family_tasks
                        WHERE family_id = ? AND status = 'pending' AND due_date < ?
                        ORDER BY due_date ASC, due_time NULLS LAST, created_at ASC
                        """,
                rowMapper,
                familyId,
                today);
    }

    public List<FamilyTask> findPending(Long familyId) {
        return jdbc.query("""
                        SELECT * FROM family_tasks
                        WHERE family_id = ? AND status = 'pending'
                        ORDER BY due_date NULLS LAST, due_time NULLS LAST, created_at ASC
                        """,
                rowMapper,
                familyId);
    }

    public List<FamilyTask> findCompleted(Long familyId) {
        return jdbc.query("""
                        SELECT * FROM family_tasks
                        WHERE family_id = ? AND status IN ('done', 'skipped')
                        ORDER BY updated_at DESC
                        """,
                rowMapper,
                familyId);
    }

    public List<FamilyTask> findChildRuleFeedbackByTopicWithin(
            Long familyId, Long topicId, Instant fromInclusive, Instant toExclusive) {
        return jdbc.query("""
                        SELECT DISTINCT task.*
                        FROM family_tasks task
                        LEFT JOIN child_rule_reviews daily_review
                          ON task.source_type = 'child_rule_review' AND task.source_id = daily_review.id
                        LEFT JOIN child_weekly_rule_reviews weekly_review
                          ON task.source_type = 'child_weekly_rule_review' AND task.source_id = weekly_review.id
                        WHERE task.family_id = ?
                          AND task.source_type IN ('child_rule_review', 'child_weekly_rule_review')
                          AND (daily_review.topic_id = ? OR weekly_review.topic_id = ?)
                          AND (task.feedback_score IS NOT NULL OR task.feedback_note IS NOT NULL)
                          AND task.updated_at >= ? AND task.updated_at < ?
                        ORDER BY task.updated_at ASC
                        """,
                rowMapper,
                familyId,
                topicId,
                topicId,
                Timestamp.from(fromInclusive),
                Timestamp.from(toExclusive));
    }

    public List<FamilyTask> findChildRegulationFeedbackByChildWithin(
            Long familyId, Long childMemberId, Instant fromInclusive, Instant toExclusive) {
        return jdbc.query("""
                        SELECT task.*
                        FROM family_tasks task
                        JOIN child_regulation_reviews review
                          ON task.source_type = 'child_regulation_review' AND task.source_id = review.id
                        WHERE task.family_id = ? AND review.child_member_id = ?
                          AND (task.feedback_score IS NOT NULL OR task.feedback_note IS NOT NULL)
                          AND task.updated_at >= ? AND task.updated_at < ?
                        ORDER BY task.updated_at ASC
                        """,
                rowMapper, familyId, childMemberId, Timestamp.from(fromInclusive), Timestamp.from(toExclusive));
    }

    private void bindMutableFields(PreparedStatement ps, FamilyTask task) throws java.sql.SQLException {
        ps.setLong(1, task.familyId());
        ps.setString(2, task.title());
        ps.setString(3, task.description());
        ps.setObject(4, task.assignedMemberId());
        ps.setObject(5, task.dueDate());
        ps.setObject(6, task.dueTime());
        ps.setString(7, task.status());
        ps.setString(8, task.sourceType());
        ps.setObject(9, task.sourceId());
        ps.setString(10, task.sensitivityLevel());
        ps.setObject(11, task.feedbackScore());
        ps.setString(12, task.feedbackNote());
        ps.setObject(13, task.outcomeFeedback() == null ? null : jsonb(writeOutcomeFeedback(task.outcomeFeedback())));
        ps.setTimestamp(14, Timestamp.from(task.createdAt()));
        ps.setTimestamp(15, Timestamp.from(task.updatedAt()));
    }

    private String writeOutcomeFeedback(TaskOutcomeFeedback feedback) {
        try {
            return objectMapper.writeValueAsString(feedback);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "任务结果反馈序列化失败");
        }
    }

    private TaskOutcomeFeedback readOutcomeFeedback(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(value, TaskOutcomeFeedback.class);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "任务结果反馈解析失败");
        }
    }

    private static PGobject jsonb(String value) throws java.sql.SQLException {
        PGobject object = new PGobject();
        object.setType("jsonb");
        object.setValue(value);
        return object;
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static Integer nullableInteger(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }
}
