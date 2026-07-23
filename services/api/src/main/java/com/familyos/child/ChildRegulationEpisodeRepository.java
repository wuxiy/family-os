package com.familyos.child;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ChildRegulationEpisodeRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    private final RowMapper<ChildRegulationEpisode> rowMapper = (rs, rowNum) -> new ChildRegulationEpisode(
            rs.getLong("id"), rs.getLong("family_id"), rs.getLong("child_member_id"), rs.getLong("journal_id"),
            rs.getObject("episode_date", LocalDate.class), rs.getString("trigger"), readList(rs.getString("observed_signals")),
            rs.getString("parent_first_response"), rs.getString("boundary_used"), rs.getString("repair_attempt"),
            rs.getString("recovery_outcome"), rs.getString("intensity"), rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildRegulationEpisodeRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public ChildRegulationEpisode insert(ChildRegulationEpisode episode) {
        String sql = """
                INSERT INTO child_regulation_episodes (
                  family_id, child_member_id, journal_id, episode_date, trigger, observed_signals,
                  parent_first_response, boundary_used, repair_attempt, recovery_outcome, intensity, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[] {"id"});
            bind(ps, episode);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪事件保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public List<ChildRegulationEpisode> findByFamilyAndChildWithin(
            Long familyId, Long childMemberId, LocalDate fromInclusive, LocalDate toInclusive) {
        return jdbc.query("""
                        SELECT * FROM child_regulation_episodes
                        WHERE family_id = ? AND child_member_id = ? AND episode_date >= ? AND episode_date <= ?
                        ORDER BY episode_date DESC, created_at DESC
                        """,
                rowMapper, familyId, childMemberId, fromInclusive, toInclusive);
    }

    public java.util.Optional<ChildRegulationEpisode> findById(Long id) {
        return jdbc.query("SELECT * FROM child_regulation_episodes WHERE id = ?", rowMapper, id).stream().findFirst();
    }

    private void bind(PreparedStatement ps, ChildRegulationEpisode episode) throws java.sql.SQLException {
        ps.setLong(1, episode.familyId());
        ps.setLong(2, episode.childMemberId());
        ps.setLong(3, episode.journalId());
        ps.setObject(4, episode.episodeDate());
        ps.setString(5, episode.trigger());
        ps.setObject(6, jsonb(writeList(episode.observedSignals())));
        ps.setString(7, episode.parentFirstResponse());
        ps.setString(8, episode.boundaryUsed());
        ps.setString(9, episode.repairAttempt());
        ps.setString(10, episode.recoveryOutcome());
        ps.setString(11, episode.intensity());
        ps.setTimestamp(12, Timestamp.from(episode.createdAt()));
        ps.setTimestamp(13, Timestamp.from(episode.updatedAt()));
    }

    private String writeList(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪事件序列化失败");
        }
    }

    private List<String> readList(String value) {
        try {
            return objectMapper.readValue(value == null ? "[]" : value, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪事件解析失败");
        }
    }

    private static PGobject jsonb(String value) throws java.sql.SQLException {
        PGobject object = new PGobject();
        object.setType("jsonb");
        object.setValue(value);
        return object;
    }
}
