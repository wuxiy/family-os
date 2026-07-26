package com.familyos.list;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class FamilyListRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<FamilyList> listRowMapper = (rs, rowNum) -> new FamilyList(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getString("title"),
            rs.getString("list_type"),
            rs.getObject("target_date", java.time.LocalDate.class),
            rs.getString("status"),
            rs.getString("source_type"),
            rs.getObject("source_draft_key", UUID.class),
            rs.getString("sensitivity_level"),
            nullableInstant(rs.getTimestamp("completed_at")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant(),
            List.of());

    private final RowMapper<FamilyListItem> itemRowMapper = (rs, rowNum) -> new FamilyListItem(
            rs.getLong("id"),
            rs.getLong("list_id"),
            rs.getInt("position"),
            rs.getString("content"),
            rs.getString("quantity"),
            rs.getString("note"),
            rs.getBoolean("checked"),
            nullableInstant(rs.getTimestamp("checked_at")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    public FamilyListRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public FamilyList insert(FamilyList list) {
        String sql = """
                INSERT INTO family_lists (
                  family_id, title, list_type, target_date, status, source_type,
                  source_draft_key, sensitivity_level, completed_at, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
                bindList(ps, list);
                return ps;
            }, keyHolder);
            Number key = keyHolder.getKey();
            if (key == null) {
                if (list.sourceDraftKey() != null) {
                    return findByFamilyIdAndSourceDraftKey(list.familyId(), list.sourceDraftKey())
                            .orElseThrow(() -> new BusinessException(
                                    ErrorCode.VALIDATION_ERROR,
                                    "清单草稿重复确认失败"));
                }
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单保存失败");
            }
            long listId = key.longValue();
            for (FamilyListItem item : list.items()) {
                insertItem(new FamilyListItem(
                        null,
                        listId,
                        item.position(),
                        item.content(),
                        item.quantity(),
                        item.note(),
                        item.checked(),
                        item.checkedAt(),
                        item.createdAt(),
                        item.updatedAt()));
            }
            return findByIdAndFamilyId(listId, list.familyId()).orElseThrow();
        } catch (DuplicateKeyException e) {
            if (list.sourceDraftKey() != null) {
                return findByFamilyIdAndSourceDraftKey(list.familyId(), list.sourceDraftKey())
                        .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "清单草稿重复确认失败"));
            }
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单保存失败");
        }
    }

    public FamilyList update(FamilyList list) {
        jdbc.update("""
                        UPDATE family_lists SET
                          title = ?, list_type = ?, target_date = ?, status = ?,
                          sensitivity_level = ?, completed_at = ?, updated_at = ?
                        WHERE id = ? AND family_id = ?
                        """,
                list.title(),
                list.listType(),
                list.targetDate(),
                list.status(),
                list.sensitivityLevel(),
                timestamp(list.completedAt()),
                Timestamp.from(list.updatedAt()),
                list.id(),
                list.familyId());
        return findByIdAndFamilyId(list.id(), list.familyId()).orElseThrow();
    }

    public FamilyListItem insertItem(FamilyListItem item) {
        String sql = """
                INSERT INTO family_list_items (
                  list_id, position, content, quantity, note, checked,
                  checked_at, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            ps.setLong(1, item.listId());
            ps.setInt(2, item.position());
            ps.setString(3, item.content());
            ps.setString(4, item.quantity());
            ps.setString(5, item.note());
            ps.setBoolean(6, item.checked());
            ps.setTimestamp(7, timestamp(item.checkedAt()));
            ps.setTimestamp(8, Timestamp.from(item.createdAt()));
            ps.setTimestamp(9, Timestamp.from(item.updatedAt()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单条目保存失败");
        }
        return findItemByIdAndListId(key.longValue(), item.listId()).orElseThrow();
    }

    public FamilyListItem updateItem(FamilyListItem item) {
        jdbc.update("""
                        UPDATE family_list_items SET
                          position = ?, content = ?, quantity = ?, note = ?,
                          checked = ?, checked_at = ?, updated_at = ?
                        WHERE id = ? AND list_id = ?
                        """,
                item.position(),
                item.content(),
                item.quantity(),
                item.note(),
                item.checked(),
                timestamp(item.checkedAt()),
                Timestamp.from(item.updatedAt()),
                item.id(),
                item.listId());
        return findItemByIdAndListId(item.id(), item.listId()).orElseThrow();
    }

    public void deleteItem(Long itemId, Long listId) {
        jdbc.update("DELETE FROM family_list_items WHERE id = ? AND list_id = ?", itemId, listId);
    }

    public Optional<FamilyList> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query("SELECT * FROM family_lists WHERE id = ? AND family_id = ?", listRowMapper, id, familyId)
                .stream()
                .findFirst()
                .map(this::withItems);
    }

    public Optional<FamilyList> findByFamilyIdAndSourceDraftKey(Long familyId, UUID sourceDraftKey) {
        return jdbc.query("""
                        SELECT * FROM family_lists
                        WHERE family_id = ? AND source_type = 'ai_inbox' AND source_draft_key = ?
                        """,
                listRowMapper,
                familyId,
                sourceDraftKey).stream().findFirst().map(this::withItems);
    }

    public Optional<FamilyListItem> findItemByIdAndListId(Long id, Long listId) {
        return jdbc.query(
                        "SELECT * FROM family_list_items WHERE id = ? AND list_id = ?",
                        itemRowMapper,
                        id,
                        listId)
                .stream()
                .findFirst();
    }

    public List<FamilyList> findByFamilyIdAndStatus(Long familyId, String status) {
        return jdbc.query("""
                        SELECT * FROM family_lists
                        WHERE family_id = ? AND status = ?
                        ORDER BY target_date NULLS LAST, updated_at DESC
                        """,
                listRowMapper,
                familyId,
                status).stream().map(this::withItems).toList();
    }

    public int itemCount(Long listId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM family_list_items WHERE list_id = ?",
                Integer.class,
                listId);
        return count == null ? 0 : count;
    }

    public int nextPosition(Long listId) {
        Integer next = jdbc.queryForObject(
                "SELECT COALESCE(max(position), -1) + 1 FROM family_list_items WHERE list_id = ?",
                Integer.class,
                listId);
        return next == null ? 0 : next;
    }

    public boolean allChecked(Long listId) {
        Boolean result = jdbc.queryForObject("""
                        SELECT count(*) > 0 AND bool_and(checked)
                        FROM family_list_items
                        WHERE list_id = ?
                        """,
                Boolean.class,
                listId);
        return Boolean.TRUE.equals(result);
    }

    private FamilyList withItems(FamilyList list) {
        List<FamilyListItem> items = jdbc.query("""
                        SELECT * FROM family_list_items
                        WHERE list_id = ?
                        ORDER BY position ASC, id ASC
                        """,
                itemRowMapper,
                list.id());
        return new FamilyList(
                list.id(),
                list.familyId(),
                list.title(),
                list.listType(),
                list.targetDate(),
                list.status(),
                list.sourceType(),
                list.sourceDraftKey(),
                list.sensitivityLevel(),
                list.completedAt(),
                list.createdAt(),
                list.updatedAt(),
                items);
    }

    private static void bindList(PreparedStatement ps, FamilyList list) throws java.sql.SQLException {
        ps.setLong(1, list.familyId());
        ps.setString(2, list.title());
        ps.setString(3, list.listType());
        ps.setObject(4, list.targetDate());
        ps.setString(5, list.status());
        ps.setString(6, list.sourceType());
        ps.setObject(7, list.sourceDraftKey());
        ps.setString(8, list.sensitivityLevel());
        ps.setTimestamp(9, timestamp(list.completedAt()));
        ps.setTimestamp(10, Timestamp.from(list.createdAt()));
        ps.setTimestamp(11, Timestamp.from(list.updatedAt()));
    }

    private static Timestamp timestamp(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }

    private static Instant nullableInstant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
