package com.familyos.memory;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class CandidateRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<MemoryCandidate> rowMapper = (rs, rowNum) -> new MemoryCandidate(
            rs.getLong("id"),
            rs.getLong("family_id"),
            nullableLong(rs.getObject("source_summary_id")),
            rs.getString("source_type"),
            nullableLong(rs.getObject("source_id")),
            rs.getObject("journal_date", LocalDate.class),
            longList(rs.getArray("source_journal_ids")),
            rs.getString("title"),
            rs.getString("content"),
            rs.getString("reason"),
            rs.getString("sensitivity_level"),
            rs.getString("status"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public CandidateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public MemoryCandidate save(MemoryCandidate candidate) {
        return candidate.id() == null ? insert(candidate) : update(candidate);
    }

    public Optional<MemoryCandidate> findById(Long id) {
        return jdbc.query("SELECT * FROM memory_candidates WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public List<MemoryCandidate> findByFamilyIdAndStatus(Long familyId, String status) {
        return jdbc.query(
                """
                SELECT * FROM memory_candidates
                WHERE family_id = ? AND status = ?
                ORDER BY journal_date DESC, created_at DESC
                """,
                rowMapper,
                familyId,
                status);
    }

    public List<MemoryCandidate> findBySourceSummaryId(Long sourceSummaryId) {
        return jdbc.query(
                """
                SELECT * FROM memory_candidates
                WHERE source_summary_id = ?
                ORDER BY created_at ASC
                """,
                rowMapper,
                sourceSummaryId);
    }

    public List<MemoryCandidate> findBySourceSummaryIdAndStatus(Long sourceSummaryId, String status) {
        return jdbc.query(
                """
                SELECT * FROM memory_candidates
                WHERE source_summary_id = ? AND status = ?
                ORDER BY created_at ASC
                """,
                rowMapper,
                sourceSummaryId,
                status);
    }

    public void deletePendingBySourceSummaryId(Long sourceSummaryId) {
        jdbc.update("DELETE FROM memory_candidates WHERE source_summary_id = ? AND source_type = 'ai_summary' AND status = 'pending'",
                sourceSummaryId);
    }

    public void deletePendingBySource(String sourceType, Long sourceId) {
        jdbc.update("""
                        DELETE FROM memory_candidates
                        WHERE source_type = ? AND source_id = ? AND status = 'pending'
                        """,
                sourceType,
                sourceId);
    }

    private MemoryCandidate insert(MemoryCandidate candidate) {
        String sql = """
                INSERT INTO memory_candidates (
                  family_id, source_summary_id, source_type, source_id, journal_date, source_journal_ids,
                  title, content, reason, sensitivity_level, status, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, candidate);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记忆候选保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    private MemoryCandidate update(MemoryCandidate candidate) {
        String sql = """
                UPDATE memory_candidates SET
                  family_id = ?, source_summary_id = ?, source_type = ?, source_id = ?,
                  journal_date = ?, source_journal_ids = ?, title = ?, content = ?,
                  reason = ?, sensitivity_level = ?, status = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, candidate);
            ps.setLong(14, candidate.id());
            return ps;
        });
        return findById(candidate.id()).orElseThrow();
    }

    private void bind(PreparedStatement ps, MemoryCandidate candidate) throws java.sql.SQLException {
        ps.setLong(1, candidate.familyId());
        ps.setObject(2, candidate.sourceSummaryId());
        ps.setString(3, candidate.sourceType());
        ps.setLong(4, candidate.sourceId());
        ps.setObject(5, candidate.journalDate());
        ps.setArray(6, ps.getConnection().createArrayOf("bigint", candidate.sourceJournalIds().toArray()));
        ps.setString(7, candidate.title());
        ps.setString(8, candidate.content());
        ps.setString(9, candidate.reason());
        ps.setString(10, candidate.sensitivityLevel());
        ps.setString(11, candidate.status());
        ps.setTimestamp(12, Timestamp.from(candidate.createdAt()));
        ps.setTimestamp(13, Timestamp.from(candidate.updatedAt()));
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
}
