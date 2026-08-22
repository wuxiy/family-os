package com.familyos.activity;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ActivityEventRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<FamilyActivityEvent> rowMapper = (rs, rowNum) -> new FamilyActivityEvent(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getString("actor_type"),
            nullableLong(rs.getObject("actor_account_id")),
            nullableLong(rs.getObject("actor_member_id")),
            rs.getString("event_type"),
            rs.getString("entity_type"),
            rs.getString("entity_id"),
            rs.getObject("metadata").toString(),
            rs.getTimestamp("occurred_at").toInstant());

    public ActivityEventRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 只追加插入；必须在业务事务内调用。 */
    public FamilyActivityEvent append(FamilyActivityEvent event) {
        String sql = """
                INSERT INTO family_activity_events (
                  family_id, actor_type, actor_account_id, actor_member_id,
                  event_type, entity_type, entity_id, metadata, occurred_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(sql, new String[] {"id"});
            ps.setLong(1, event.familyId());
            ps.setString(2, event.actorType());
            if (event.actorAccountId() == null) {
                ps.setObject(3, null);
            } else {
                ps.setLong(3, event.actorAccountId());
            }
            if (event.actorMemberId() == null) {
                ps.setObject(4, null);
            } else {
                ps.setLong(4, event.actorMemberId());
            }
            ps.setString(5, event.eventType());
            ps.setString(6, event.entityType());
            ps.setString(7, event.entityId());
            ps.setString(8, event.metadataJson() == null ? "{}" : event.metadataJson());
            ps.setTimestamp(9, Timestamp.from(event.occurredAt() == null ? Instant.now() : event.occurredAt()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key != null) {
            FamilyActivityEvent saved = findById(key.longValue());
            if (saved != null) {
                return saved;
            }
        }
        return event;
    }

    public List<FamilyActivityEvent> findByFamily(Long familyId, int limit) {
        return jdbc.query(
                "SELECT * FROM family_activity_events WHERE family_id = ? ORDER BY occurred_at DESC, id DESC LIMIT ?",
                rowMapper,
                familyId,
                limit);
    }

    public Map<String, Long> countByType(Long familyId) {
        Map<String, Long> counts = new HashMap<>();
        jdbc.query(
                "SELECT event_type, COUNT(*) AS total FROM family_activity_events WHERE family_id = ? GROUP BY event_type",
                rs -> {
                    counts.put(rs.getString("event_type"), rs.getLong("total"));
                },
                familyId);
        return counts;
    }

    public long countAll() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM family_activity_events", Long.class);
        return count == null ? 0 : count;
    }

    private FamilyActivityEvent findById(Long id) {
        return jdbc.query("SELECT * FROM family_activity_events WHERE id = ?", rowMapper, id).stream()
                .findFirst()
                .orElse(null);
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
