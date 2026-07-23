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
public class ChildRegulationReviewRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final RowMapper<ChildRegulationReview> rowMapper = (rs, rowNum) -> new ChildRegulationReview(
            rs.getLong("id"), rs.getLong("family_id"), rs.getLong("child_member_id"),
            rs.getObject("window_start", LocalDate.class), rs.getObject("window_end", LocalDate.class),
            longList(rs.getArray("source_episode_ids")), longList(rs.getArray("source_task_ids")),
            readCoverage(rs.getString("evidence_coverage")), readList(rs.getString("facts")), readList(rs.getString("possible_triggers")),
            rs.getString("connection_script"), rs.getString("boundary_script"), rs.getString("repair_action"),
            rs.getString("next_observation"), rs.getString("support_note"), rs.getDouble("confidence"),
            nullableLong(rs.getObject("task_id")), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant());

    public ChildRegulationReviewRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public ChildRegulationReview insert(ChildRegulationReview review) {
        String sql = """
                INSERT INTO child_regulation_reviews (
                  family_id, child_member_id, window_start, window_end, source_episode_ids, source_task_ids,
                  evidence_coverage, facts, possible_triggers, connection_script, boundary_script, repair_action,
                  next_observation, support_note, confidence, task_id, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[] {"id"});
            bind(ps, review);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪共调复盘保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public Optional<ChildRegulationReview> findById(Long id) {
        return jdbc.query("SELECT * FROM child_regulation_reviews WHERE id = ?", rowMapper, id).stream().findFirst();
    }

    public Optional<ChildRegulationReview> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query("SELECT * FROM child_regulation_reviews WHERE id = ? AND family_id = ?", rowMapper, id, familyId)
                .stream().findFirst();
    }

    public List<ChildRegulationReview> findRecentByFamilyAndChild(Long familyId, Long childMemberId, int limit) {
        return jdbc.query("""
                        SELECT * FROM child_regulation_reviews
                        WHERE family_id = ? AND child_member_id = ?
                        ORDER BY window_end DESC, created_at DESC
                        LIMIT ?
                        """,
                rowMapper, familyId, childMemberId, limit);
    }

    public void attachTask(Long familyId, Long reviewId, Long taskId) {
        jdbc.update("""
                        UPDATE child_regulation_reviews
                        SET task_id = ?, updated_at = now()
                        WHERE id = ? AND family_id = ?
                        """, taskId, reviewId, familyId);
    }

    private void bind(PreparedStatement ps, ChildRegulationReview review) throws java.sql.SQLException {
        ps.setLong(1, review.familyId());
        ps.setLong(2, review.childMemberId());
        ps.setObject(3, review.windowStart());
        ps.setObject(4, review.windowEnd());
        ps.setArray(5, ps.getConnection().createArrayOf("bigint", review.sourceEpisodeIds().toArray()));
        ps.setArray(6, ps.getConnection().createArrayOf("bigint", review.sourceTaskIds().toArray()));
        ps.setObject(7, jsonb(write(review.evidenceCoverage())));
        ps.setObject(8, jsonb(write(review.facts())));
        ps.setObject(9, jsonb(write(review.possibleTriggers())));
        ps.setString(10, review.connectionScript());
        ps.setString(11, review.boundaryScript());
        ps.setString(12, review.repairAction());
        ps.setString(13, review.nextObservation());
        ps.setString(14, review.supportNote());
        ps.setDouble(15, review.confidence());
        ps.setObject(16, review.taskId());
        ps.setTimestamp(17, Timestamp.from(review.createdAt()));
        ps.setTimestamp(18, Timestamp.from(review.updatedAt()));
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪共调复盘序列化失败");
        }
    }

    private List<String> readList(String value) {
        try {
            return objectMapper.readValue(value == null ? "[]" : value, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪共调复盘解析失败");
        }
    }

    private ChildRegulationEvidenceCoverage readCoverage(String value) {
        try {
            return objectMapper.readValue(value == null ? "{}" : value, ChildRegulationEvidenceCoverage.class);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪共调证据解析失败");
        }
    }

    private static PGobject jsonb(String value) throws java.sql.SQLException {
        PGobject object = new PGobject();
        object.setType("jsonb");
        object.setValue(value);
        return object;
    }

    private static List<Long> longList(Array array) throws java.sql.SQLException {
        if (array == null) return List.of();
        Object raw = array.getArray();
        if (raw instanceof Long[] values) return Arrays.asList(values);
        if (raw instanceof Object[] values) return Arrays.stream(values).map(value -> ((Number) value).longValue()).toList();
        return List.of();
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
