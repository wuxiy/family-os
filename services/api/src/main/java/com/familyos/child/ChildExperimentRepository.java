package com.familyos.child;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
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
public class ChildExperimentRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<ChildRuleExperiment> rowMapper = (rs, rowNum) -> new ChildRuleExperiment(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("topic_id"),
            rs.getString("title"),
            rs.getString("hypothesis"),
            stringJsonList(rs.getString("strategy_steps")),
            rs.getString("success_signal"),
            rs.getObject("start_date", LocalDate.class),
            rs.getObject("end_date", LocalDate.class),
            rs.getString("status"),
            nullableLong(rs.getObject("created_from_review_id")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildExperimentRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public ChildRuleExperiment insert(ChildRuleExperiment experiment) {
        String sql = """
                INSERT INTO child_rule_experiments (
                  family_id, topic_id, title, hypothesis, strategy_steps, success_signal,
                  start_date, end_date, status, created_from_review_id, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
                bind(ps, experiment);
                return ps;
            }, keyHolder);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "当前规则主题已有进行中的实验");
        }
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则实验保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public ChildRuleExperiment update(ChildRuleExperiment experiment) {
        String sql = """
                UPDATE child_rule_experiments SET
                  family_id = ?, topic_id = ?, title = ?, hypothesis = ?, strategy_steps = ?,
                  success_signal = ?, start_date = ?, end_date = ?, status = ?,
                  created_from_review_id = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql);
                bind(ps, experiment);
                ps.setLong(13, experiment.id());
                return ps;
            });
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "当前规则主题已有进行中的实验");
        }
        return findById(experiment.id()).orElseThrow();
    }

    public Optional<ChildRuleExperiment> findById(Long id) {
        return jdbc.query("SELECT * FROM child_rule_experiments WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public Optional<ChildRuleExperiment> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                "SELECT * FROM child_rule_experiments WHERE id = ? AND family_id = ?",
                rowMapper,
                id,
                familyId).stream().findFirst();
    }

    public Optional<ChildRuleExperiment> findCurrentByTopic(Long familyId, Long topicId) {
        return jdbc.query("""
                        SELECT * FROM child_rule_experiments
                        WHERE family_id = ? AND topic_id = ? AND status = 'active'
                        ORDER BY updated_at DESC
                        LIMIT 1
                        """,
                rowMapper,
                familyId,
                topicId).stream().findFirst();
    }

    private void bind(PreparedStatement ps, ChildRuleExperiment experiment) throws java.sql.SQLException {
        ps.setLong(1, experiment.familyId());
        ps.setLong(2, experiment.topicId());
        ps.setString(3, experiment.title());
        ps.setString(4, experiment.hypothesis());
        ps.setObject(5, jsonb(writeList(experiment.strategySteps())));
        ps.setString(6, experiment.successSignal());
        ps.setObject(7, experiment.startDate());
        ps.setObject(8, experiment.endDate());
        ps.setString(9, experiment.status());
        ps.setObject(10, experiment.createdFromReviewId());
        ps.setTimestamp(11, Timestamp.from(experiment.createdAt()));
        ps.setTimestamp(12, Timestamp.from(experiment.updatedAt()));
    }

    private String writeList(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则实验序列化失败");
        }
    }

    private List<String> stringJsonList(String json) {
        try {
            return objectMapper.readValue(json == null ? "[]" : json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则实验解析失败");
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
