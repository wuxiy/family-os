package com.familyos.list;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class FamilyListTemplateRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<FamilyListTemplate> rowMapper = (rs, rowNum) -> new FamilyListTemplate(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getString("title"),
            rs.getString("list_type"),
            stringList(rs.getArray("items")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public FamilyListTemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<FamilyListTemplate> listByFamily(Long familyId) {
        return jdbc.query(
                "SELECT * FROM family_list_templates WHERE family_id = ? ORDER BY updated_at DESC, id DESC",
                rowMapper, familyId);
    }

    public Optional<FamilyListTemplate> find(Long familyId, Long id) {
        return jdbc.query(
                "SELECT * FROM family_list_templates WHERE family_id = ? AND id = ?",
                rowMapper, familyId, id).stream().findFirst();
    }

    public FamilyListTemplate insert(FamilyListTemplate template) {
        String sql = """
                INSERT INTO family_list_templates (family_id, title, list_type, items)
                VALUES (?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            ps.setLong(1, template.familyId());
            ps.setString(2, template.title());
            ps.setString(3, template.listType());
            ps.setArray(4, con.createArrayOf("text", template.items().toArray()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "模板保存失败");
        }
        return find(template.familyId(), key.longValue()).orElseThrow();
    }

    public boolean delete(Long familyId, Long id) {
        return jdbc.update(
                "DELETE FROM family_list_templates WHERE family_id = ? AND id = ?",
                familyId, id) > 0;
    }

    private static List<String> stringList(Array array) throws java.sql.SQLException {
        if (array == null) {
            return List.of();
        }
        Object raw = array.getArray();
        if (!(raw instanceof String[] values)) {
            return List.of();
        }
        return List.of(values);
    }
}
