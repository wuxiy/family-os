package com.familyos.journal;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class JournalRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<DailyJournal> rowMapper = (rs, rowNum) -> new DailyJournal(
            rs.getLong("id"),
            rs.getLong("family_id"),
            nullableLong(rs.getObject("author_member_id")),
            rs.getObject("journal_date", LocalDate.class),
            rs.getString("content"),
            longList(rs.getArray("involved_member_ids")),
            stringList(rs.getArray("tags")),
            rs.getString("mood"),
            rs.getBoolean("has_conflict"),
            rs.getString("memorable_moment"),
            rs.getString("tomorrow_attention"),
            rs.getString("sensitivity_level"),
            rs.getBoolean("ai_allowed"),
            rs.getBoolean("memory_candidate_allowed"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public JournalRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DailyJournal insert(DailyJournal journal) {
        String sql = """
                INSERT INTO daily_journals (
                  family_id, author_member_id, journal_date, content, involved_member_ids,
                  tags, mood, has_conflict, memorable_moment, tomorrow_attention,
                  sensitivity_level, ai_allowed, memory_candidate_allowed, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bindMutableFields(ps, journal);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public DailyJournal update(DailyJournal journal) {
        String sql = """
                UPDATE daily_journals SET
                  family_id = ?, author_member_id = ?, journal_date = ?, content = ?,
                  involved_member_ids = ?, tags = ?, mood = ?, has_conflict = ?,
                  memorable_moment = ?, tomorrow_attention = ?, sensitivity_level = ?,
                  ai_allowed = ?, memory_candidate_allowed = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bindMutableFields(ps, journal);
            ps.setLong(16, journal.id());
            return ps;
        });
        return findById(journal.id()).orElseThrow();
    }

    public Optional<DailyJournal> findById(Long id) {
        List<DailyJournal> rows = jdbc.query(
                "SELECT * FROM daily_journals WHERE id = ?",
                rowMapper,
                id);
        return rows.stream().findFirst();
    }

    public List<DailyJournal> findByFamilyIdAndJournalDateOrderByCreatedAtAsc(Long familyId, LocalDate date) {
        return jdbc.query(
                "SELECT * FROM daily_journals WHERE family_id = ? AND journal_date = ? ORDER BY created_at ASC",
                rowMapper,
                familyId,
                date);
    }

    public List<DailyJournal> findBetweenExclusive(Long familyId, LocalDate fromInclusive, LocalDate toExclusive) {
        return jdbc.query(
                """
                SELECT * FROM daily_journals
                WHERE family_id = ? AND journal_date >= ? AND journal_date < ?
                ORDER BY journal_date DESC, created_at DESC
                """,
                rowMapper,
                familyId,
                fromInclusive,
                toExclusive);
    }

    public List<JournalDayStatus> countByDateBetween(Long familyId, LocalDate fromInclusive, LocalDate toExclusive) {
        List<Map.Entry<LocalDate, Integer>> rows = jdbc.query(
                """
                SELECT journal_date, COUNT(*) AS journal_count
                FROM daily_journals
                WHERE family_id = ? AND journal_date >= ? AND journal_date < ?
                GROUP BY journal_date
                ORDER BY journal_date ASC
                """,
                (rs, rowNum) -> Map.entry(
                        rs.getObject("journal_date", LocalDate.class),
                        rs.getInt("journal_count")),
                familyId,
                fromInclusive,
                toExclusive);
        Map<LocalDate, Integer> counts = new HashMap<>();
        for (Map.Entry<LocalDate, Integer> row : rows) {
            counts.put(row.getKey(), row.getValue());
        }
        return fromInclusive.datesUntil(toExclusive)
                .map(date -> {
                    int count = counts.getOrDefault(date, 0);
                    return new JournalDayStatus(date, count, count > 0);
                })
                .toList();
    }

    public void deleteById(Long id) {
        jdbc.update("DELETE FROM daily_journals WHERE id = ?", id);
    }

    public boolean existsByFamilyIdAndMemberReference(Long familyId, Long memberId) {
        Boolean exists = jdbc.queryForObject(
                """
                SELECT EXISTS (
                  SELECT 1
                  FROM daily_journals
                  WHERE family_id = ?
                    AND (author_member_id = ? OR ? = ANY(involved_member_ids))
                )
                """,
                Boolean.class,
                familyId,
                memberId,
                memberId);
        return Boolean.TRUE.equals(exists);
    }

    private void bindMutableFields(PreparedStatement ps, DailyJournal journal) throws java.sql.SQLException {
        ps.setLong(1, journal.familyId());
        if (journal.authorMemberId() == null) {
            ps.setObject(2, null);
        } else {
            ps.setLong(2, journal.authorMemberId());
        }
        ps.setObject(3, journal.journalDate());
        ps.setString(4, journal.content());
        ps.setArray(5, ps.getConnection().createArrayOf("bigint", journal.involvedMemberIds().toArray()));
        ps.setArray(6, ps.getConnection().createArrayOf("text", journal.tags().toArray()));
        ps.setString(7, journal.mood());
        ps.setBoolean(8, journal.hasConflict());
        ps.setString(9, journal.memorableMoment());
        ps.setString(10, journal.tomorrowAttention());
        ps.setString(11, journal.sensitivityLevel());
        ps.setBoolean(12, journal.aiAllowed());
        ps.setBoolean(13, journal.memoryCandidateAllowed());
        ps.setTimestamp(14, Timestamp.from(journal.createdAt()));
        ps.setTimestamp(15, Timestamp.from(journal.updatedAt()));
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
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

    private static List<String> stringList(Array array) throws java.sql.SQLException {
        if (array == null) {
            return List.of();
        }
        Object raw = array.getArray();
        if (raw instanceof String[] values) {
            return Arrays.asList(values);
        }
        if (raw instanceof Object[] values) {
            return Arrays.stream(values).map(String::valueOf).toList();
        }
        return List.of();
    }
}
