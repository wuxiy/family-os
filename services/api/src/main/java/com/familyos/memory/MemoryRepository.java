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
public class MemoryRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<FamilyMemory> rowMapper = (rs, rowNum) -> new FamilyMemory(
            rs.getLong("id"),
            rs.getLong("family_id"),
            nullableLong(rs.getObject("source_candidate_id")),
            rs.getString("title"),
            rs.getString("content"),
            stringList(rs.getArray("tags")),
            rs.getObject("occurred_date", LocalDate.class),
            rs.getString("sensitivity_level"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public MemoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public FamilyMemory save(FamilyMemory memory) {
        return memory.id() == null ? insert(memory) : update(memory);
    }

    public Optional<FamilyMemory> findById(Long id) {
        return jdbc.query("SELECT * FROM family_memories WHERE id = ?", rowMapper, id)
                .stream()
                .findFirst();
    }

    public boolean existsById(Long id) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM family_memories WHERE id = ?", Integer.class, id);
        return count != null && count > 0;
    }

    public long countByFamilyId(Long familyId) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM family_memories WHERE family_id = ?", Long.class, familyId);
        return count == null ? 0 : count;
    }

    public List<FamilyMemory> findByFamilyIdOrderByOccurredDateDesc(Long familyId) {
        return jdbc.query(
                """
                SELECT * FROM family_memories
                WHERE family_id = ?
                ORDER BY occurred_date DESC, created_at DESC
                """,
                rowMapper,
                familyId);
    }

    public void deleteById(Long id) {
        jdbc.update("DELETE FROM family_memories WHERE id = ?", id);
    }

    private FamilyMemory insert(FamilyMemory memory) {
        String sql = """
                INSERT INTO family_memories (
                  family_id, source_candidate_id, title, content, tags, occurred_date,
                  sensitivity_level, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, memory);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭记忆保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    private FamilyMemory update(FamilyMemory memory) {
        String sql = """
                UPDATE family_memories SET
                  family_id = ?, source_candidate_id = ?, title = ?, content = ?, tags = ?,
                  occurred_date = ?, sensitivity_level = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, memory);
            ps.setLong(10, memory.id());
            return ps;
        });
        return findById(memory.id()).orElseThrow();
    }

    private void bind(PreparedStatement ps, FamilyMemory memory) throws java.sql.SQLException {
        ps.setLong(1, memory.familyId());
        if (memory.sourceCandidateId() == null) {
            ps.setObject(2, null);
        } else {
            ps.setLong(2, memory.sourceCandidateId());
        }
        ps.setString(3, memory.title());
        ps.setString(4, memory.content());
        ps.setArray(5, ps.getConnection().createArrayOf("text", memory.tags().toArray()));
        ps.setObject(6, memory.occurredDate());
        ps.setString(7, memory.sensitivityLevel());
        ps.setTimestamp(8, Timestamp.from(memory.createdAt()));
        ps.setTimestamp(9, Timestamp.from(memory.updatedAt()));
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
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
