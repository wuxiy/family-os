package com.familyos.child;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ChildTopicRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<ChildGrowthTopic> rowMapper = (rs, rowNum) -> new ChildGrowthTopic(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("child_member_id"),
            rs.getString("title"),
            rs.getString("category"),
            rs.getString("description"),
            rs.getString("status"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public ChildTopicRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ChildGrowthTopic insert(ChildGrowthTopic topic) {
        String sql = """
                INSERT INTO child_growth_topics (
                  family_id, child_member_id, title, category, description, status, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            bind(ps, topic);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则主题保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public ChildGrowthTopic update(ChildGrowthTopic topic) {
        String sql = """
                UPDATE child_growth_topics SET
                  family_id = ?, child_member_id = ?, title = ?, category = ?, description = ?,
                  status = ?, created_at = ?, updated_at = ?
                WHERE id = ?
                """;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql);
            bind(ps, topic);
            ps.setLong(9, topic.id());
            return ps;
        });
        return findById(topic.id()).orElseThrow();
    }

    public Optional<ChildGrowthTopic> findById(Long id) {
        return jdbc.query("SELECT * FROM child_growth_topics WHERE id = ?", rowMapper, id).stream().findFirst();
    }

    public Optional<ChildGrowthTopic> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                "SELECT * FROM child_growth_topics WHERE id = ? AND family_id = ?",
                rowMapper,
                id,
                familyId).stream().findFirst();
    }

    public List<ChildGrowthTopic> findByFamilyId(Long familyId, String status) {
        if (status == null) {
            return jdbc.query("""
                            SELECT * FROM child_growth_topics
                            WHERE family_id = ?
                            ORDER BY status ASC, updated_at DESC
                            """,
                    rowMapper,
                    familyId);
        }
        return jdbc.query("""
                        SELECT * FROM child_growth_topics
                        WHERE family_id = ? AND status = ?
                        ORDER BY updated_at DESC
                        """,
                rowMapper,
                familyId,
                status);
    }

    private static void bind(PreparedStatement ps, ChildGrowthTopic topic) throws java.sql.SQLException {
        ps.setLong(1, topic.familyId());
        ps.setLong(2, topic.childMemberId());
        ps.setString(3, topic.title());
        ps.setString(4, topic.category());
        ps.setString(5, topic.description());
        ps.setString(6, topic.status());
        ps.setTimestamp(7, Timestamp.from(topic.createdAt()));
        ps.setTimestamp(8, Timestamp.from(topic.updatedAt()));
    }
}
