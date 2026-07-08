package com.familyos.child;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ChildEntryRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<ChildGrowthEntry> rowMapper = (rs, rowNum) -> new ChildGrowthEntry(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("topic_id"),
            rs.getLong("journal_id"),
            rs.getObject("entry_date", LocalDate.class),
            rs.getString("rule_name"),
            rs.getString("scene"),
            rs.getString("child_reaction"),
            rs.getString("parent_response"),
            rs.getString("outcome"),
            rs.getString("next_observation"),
            rs.getString("intensity"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildEntryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ChildGrowthEntry insert(ChildGrowthEntry entry) {
        String sql = """
                INSERT INTO child_growth_entries (
                  family_id, topic_id, journal_id, entry_date, rule_name, scene, child_reaction,
                  parent_response, outcome, next_observation, intensity, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, entry);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "小小少年记录保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public ChildGrowthEntry update(ChildGrowthEntry entry) {
        String sql = """
                UPDATE child_growth_entries SET
                  family_id = ?, topic_id = ?, journal_id = ?, entry_date = ?, rule_name = ?,
                  scene = ?, child_reaction = ?, parent_response = ?, outcome = ?,
                  next_observation = ?, intensity = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, entry);
            ps.setLong(14, entry.id());
            return ps;
        });
        return findById(entry.id()).orElseThrow();
    }

    public Optional<ChildGrowthEntry> findById(Long id) {
        return jdbc.query("SELECT * FROM child_growth_entries WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public Optional<ChildGrowthEntry> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                "SELECT * FROM child_growth_entries WHERE id = ? AND family_id = ?",
                rowMapper,
                id,
                familyId).stream().findFirst();
    }

    public List<ChildGrowthEntry> findByFamilyId(Long familyId, Long topicId, LocalDate dateFrom, LocalDate dateTo) {
        StringBuilder sql = new StringBuilder("""
                SELECT * FROM child_growth_entries
                WHERE family_id = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(familyId);
        if (topicId != null) {
            sql.append(" AND topic_id = ?");
            args.add(topicId);
        }
        if (dateFrom != null) {
            sql.append(" AND entry_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null) {
            sql.append(" AND entry_date <= ?");
            args.add(dateTo);
        }
        sql.append(" ORDER BY entry_date DESC, created_at DESC");
        return jdbc.query(sql.toString(), rowMapper, args.toArray());
    }

    public List<ChildGrowthEntry> findRecentByTopic(Long familyId, Long topicId, LocalDate fromInclusive, LocalDate toInclusive) {
        return jdbc.query("""
                        SELECT * FROM child_growth_entries
                        WHERE family_id = ? AND topic_id = ? AND entry_date >= ? AND entry_date <= ?
                        ORDER BY entry_date DESC, created_at DESC
                        """,
                rowMapper,
                familyId,
                topicId,
                fromInclusive,
                toInclusive);
    }

    public int countRecentByTopic(Long familyId, Long topicId, LocalDate fromInclusive, LocalDate toInclusive) {
        Integer count = jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM child_growth_entries
                        WHERE family_id = ? AND topic_id = ? AND entry_date >= ? AND entry_date <= ?
                        """,
                Integer.class,
                familyId,
                topicId,
                fromInclusive,
                toInclusive);
        return count == null ? 0 : count;
    }

    private static void bind(PreparedStatement ps, ChildGrowthEntry entry) throws java.sql.SQLException {
        ps.setLong(1, entry.familyId());
        ps.setLong(2, entry.topicId());
        ps.setLong(3, entry.journalId());
        ps.setObject(4, entry.entryDate());
        ps.setString(5, entry.ruleName());
        ps.setString(6, entry.scene());
        ps.setString(7, entry.childReaction());
        ps.setString(8, entry.parentResponse());
        ps.setString(9, entry.outcome());
        ps.setString(10, entry.nextObservation());
        ps.setString(11, entry.intensity());
        ps.setTimestamp(12, Timestamp.from(entry.createdAt()));
        ps.setTimestamp(13, Timestamp.from(entry.updatedAt()));
    }
}
