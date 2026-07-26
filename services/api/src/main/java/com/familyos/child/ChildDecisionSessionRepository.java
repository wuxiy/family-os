package com.familyos.child;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ChildDecisionSessionRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final RowMapper<ChildDecisionSession> rowMapper = (rs, rowNum) -> new ChildDecisionSession(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("child_member_id"),
            rs.getString("query"),
            rs.getString("decision_mode"),
            readSources(rs.getString("source_snapshot_json")),
            nullableLong(rs.getObject("previous_decision_session_id")),
            rs.getString("adjustment_reason"),
            rs.getString("adjustment_observation"),
            rs.getString("confirmation_key"),
            nullableLong(rs.getObject("confirmed_task_id")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildDecisionSessionRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public Optional<ChildDecisionSession> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                        "SELECT * FROM child_decision_sessions WHERE id = ? AND family_id = ?",
                        rowMapper,
                        id,
                        familyId)
                .stream()
                .findFirst();
    }

    public Optional<ChildDecisionSession> findByConfirmationKey(Long familyId, String confirmationKey) {
        return jdbc.query(
                        "SELECT * FROM child_decision_sessions WHERE family_id = ? AND confirmation_key = ?::uuid",
                        rowMapper,
                        familyId,
                        confirmationKey)
                .stream()
                .findFirst();
    }

    public List<ChildDecisionSession> findRecentConfirmed(Long familyId, Long childMemberId, int limit) {
        return jdbc.query(
                """
                SELECT * FROM child_decision_sessions
                WHERE family_id = ? AND child_member_id = ? AND confirmed_task_id IS NOT NULL
                ORDER BY created_at DESC
                LIMIT ?
                """,
                rowMapper,
                familyId,
                childMemberId,
                limit);
    }

    public boolean claim(ChildDecisionSession session) {
        String sql = """
                INSERT INTO child_decision_sessions (
                  family_id, child_member_id, query, decision_mode, source_snapshot_json,
                  previous_decision_session_id, adjustment_reason, adjustment_observation,
                  confirmation_key, confirmed_task_id, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::uuid, ?, ?, ?)
                ON CONFLICT (family_id, confirmation_key) DO NOTHING
                """;
        int updated = jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql);
            ps.setLong(1, session.familyId());
            ps.setLong(2, session.childMemberId());
            ps.setString(3, session.query());
            ps.setString(4, session.decisionMode());
            ps.setObject(5, jsonb(write(session.sourceSnapshot())));
            ps.setObject(6, session.previousDecisionSessionId());
            ps.setString(7, session.adjustmentReason());
            ps.setString(8, session.adjustmentObservation());
            ps.setString(9, session.confirmationKey());
            ps.setObject(10, session.confirmedTaskId());
            ps.setTimestamp(11, Timestamp.from(session.createdAt()));
            ps.setTimestamp(12, Timestamp.from(session.updatedAt()));
            return ps;
        });
        return updated == 1;
    }

    public ChildDecisionSession attachTask(Long familyId, String confirmationKey, Long taskId, Instant updatedAt) {
        jdbc.update(
                """
                UPDATE child_decision_sessions
                SET confirmed_task_id = ?, updated_at = ?
                WHERE family_id = ? AND confirmation_key = ?::uuid AND confirmed_task_id IS NULL
                """,
                taskId,
                Timestamp.from(updatedAt),
                familyId,
                confirmationKey);
        return findByConfirmationKey(familyId, confirmationKey)
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "决策会话保存失败"));
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "决策来源快照序列化失败");
        }
    }

    private List<ChildDecisionSource> readSources(String value) {
        try {
            return objectMapper.readValue(value == null ? "[]" : value, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "决策来源快照解析失败");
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
}
