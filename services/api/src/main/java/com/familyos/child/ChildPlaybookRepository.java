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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ChildPlaybookRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<ChildRulePlaybook> rowMapper = (rs, rowNum) -> new ChildRulePlaybook(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("topic_id"),
            nullableLong(rs.getObject("experiment_id")),
            rs.getString("title"),
            rs.getString("goal"),
            rs.getString("scenario"),
            stringJsonList(rs.getString("action_steps")),
            stringJsonList(rs.getString("scripts")),
            stringJsonList(rs.getString("avoidances")),
            stringJsonList(rs.getString("fallback_steps")),
            rs.getString("success_signal"),
            rs.getString("evidence_summary"),
            rs.getString("status"),
            rs.getInt("version"),
            nullableLong(rs.getObject("created_from_review_id")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildPlaybookRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public ChildRulePlaybook insert(ChildRulePlaybook playbook) {
        String sql = """
                INSERT INTO child_rule_playbooks (
                  family_id, topic_id, experiment_id, title, goal, scenario,
                  action_steps, scripts, avoidances, fallback_steps, success_signal,
                  evidence_summary, status, version, created_from_review_id, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
                bind(ps, playbook);
                return ps;
            }, keyHolder);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "当前规则主题已有进行中的剧本");
        }
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则剧本保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public ChildRulePlaybook update(ChildRulePlaybook playbook) {
        String sql = """
                UPDATE child_rule_playbooks SET
                  family_id = ?, topic_id = ?, experiment_id = ?, title = ?, goal = ?, scenario = ?,
                  action_steps = ?, scripts = ?, avoidances = ?, fallback_steps = ?, success_signal = ?,
                  evidence_summary = ?, status = ?, version = ?, created_from_review_id = ?,
                  created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql);
                bind(ps, playbook);
                ps.setLong(18, playbook.id());
                return ps;
            });
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "当前规则主题已有进行中的剧本");
        }
        return findById(playbook.id()).orElseThrow();
    }

    public Optional<ChildRulePlaybook> findById(Long id) {
        return jdbc.query("SELECT * FROM child_rule_playbooks WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public Optional<ChildRulePlaybook> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                "SELECT * FROM child_rule_playbooks WHERE id = ? AND family_id = ?",
                rowMapper,
                id,
                familyId).stream().findFirst();
    }

    public Optional<ChildRulePlaybook> findCurrentByTopic(Long familyId, Long topicId) {
        return jdbc.query("""
                        SELECT * FROM child_rule_playbooks
                        WHERE family_id = ? AND topic_id = ? AND status = 'active'
                        ORDER BY updated_at DESC
                        LIMIT 1
                        """,
                rowMapper,
                familyId,
                topicId).stream().findFirst();
    }

    public List<ChildRulePlaybook> findActiveByFamilyId(Long familyId) {
        return jdbc.query("""
                        SELECT * FROM child_rule_playbooks
                        WHERE family_id = ? AND status = 'active'
                        ORDER BY updated_at DESC
                        """, rowMapper, familyId);
    }

    public void supersedeCurrentByTopic(Long familyId, Long topicId, Instant updatedAt) {
        jdbc.update("""
                        UPDATE child_rule_playbooks
                        SET status = 'superseded', updated_at = ?
                        WHERE family_id = ? AND topic_id = ? AND status = 'active'
                        """,
                Timestamp.from(updatedAt),
                familyId,
                topicId);
    }

    private void bind(PreparedStatement ps, ChildRulePlaybook playbook) throws java.sql.SQLException {
        ps.setLong(1, playbook.familyId());
        ps.setLong(2, playbook.topicId());
        ps.setObject(3, playbook.experimentId());
        ps.setString(4, playbook.title());
        ps.setString(5, playbook.goal());
        ps.setString(6, playbook.scenario());
        ps.setObject(7, jsonb(writeList(playbook.actionSteps())));
        ps.setObject(8, jsonb(writeList(playbook.scripts())));
        ps.setObject(9, jsonb(writeList(playbook.avoidances())));
        ps.setObject(10, jsonb(writeList(playbook.fallbackSteps())));
        ps.setString(11, playbook.successSignal());
        ps.setString(12, playbook.evidenceSummary());
        ps.setString(13, playbook.status());
        ps.setInt(14, playbook.version() == null ? 1 : playbook.version());
        ps.setObject(15, playbook.createdFromReviewId());
        ps.setTimestamp(16, Timestamp.from(playbook.createdAt()));
        ps.setTimestamp(17, Timestamp.from(playbook.updatedAt()));
    }

    private String writeList(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则剧本序列化失败");
        }
    }

    private List<String> stringJsonList(String json) {
        try {
            return objectMapper.readValue(json == null ? "[]" : json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则剧本解析失败");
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
