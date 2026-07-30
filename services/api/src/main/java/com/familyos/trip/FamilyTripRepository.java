package com.familyos.trip;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class FamilyTripRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<FamilyTrip> tripRowMapper = (rs, rowNum) -> new FamilyTrip(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getString("title"),
            rs.getString("destination"),
            rs.getObject("start_date", LocalDate.class),
            rs.getObject("end_date", LocalDate.class),
            rs.getString("status"),
            rs.getString("notes"),
            rs.getString("sensitivity_level"),
            nullableInstant(rs.getTimestamp("completed_at")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant(),
            List.of(),
            List.of(),
            List.of());

    private final RowMapper<FamilyTripItineraryItem> itineraryRowMapper = (rs, rowNum) ->
            new FamilyTripItineraryItem(
                    rs.getLong("id"),
                    rs.getLong("trip_id"),
                    rs.getObject("item_date", LocalDate.class),
                    rs.getObject("start_time", LocalTime.class),
                    rs.getObject("end_time", LocalTime.class),
                    rs.getInt("position"),
                    rs.getString("title"),
                    rs.getString("location"),
                    rs.getString("notes"),
                    rs.getTimestamp("created_at").toInstant(),
                    rs.getTimestamp("updated_at").toInstant());

    private final RowMapper<FamilyTripPreparationList> preparationListRowMapper = (rs, rowNum) ->
            new FamilyTripPreparationList(
                    rs.getLong("list_id"),
                    rs.getString("title"),
                    rs.getString("list_type"),
                    rs.getObject("target_date", LocalDate.class),
                    rs.getString("status"),
                    rs.getString("sensitivity_level"),
                    rs.getInt("completed_item_count"),
                    rs.getInt("total_item_count"));

    public FamilyTripRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<FamilyTrip> findByFamilyIdAndStatus(Long familyId, String status) {
        String order = "active".equals(status)
                ? "start_date ASC, id ASC"
                : "end_date DESC, id DESC";
        return jdbc.query(
                        "SELECT * FROM family_trips WHERE family_id = ? AND status = ? ORDER BY " + order,
                        tripRowMapper,
                        familyId,
                        status)
                .stream()
                .map(this::withDetails)
                .toList();
    }

    public Optional<FamilyTrip> findByIdAndFamilyId(Long id, Long familyId) {
        return jdbc.query(
                        "SELECT * FROM family_trips WHERE id = ? AND family_id = ?",
                        tripRowMapper,
                        id,
                        familyId)
                .stream()
                .findFirst()
                .map(this::withDetails);
    }

    public FamilyTrip insert(FamilyTrip trip) {
        String sql = """
                INSERT INTO family_trips (
                  family_id, title, destination, start_date, end_date, status,
                  notes, sensitivity_level, completed_at, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, new String[] {"id"});
            bindTrip(statement, trip);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("创建旅行后未返回主键");
        }
        long id = key.longValue();
        replaceMembers(id, trip.memberIds());
        return findByIdAndFamilyId(id, trip.familyId())
                .orElseThrow(() -> new IllegalStateException("创建旅行后无法读取"));
    }

    public FamilyTrip update(FamilyTrip trip) {
        int updated = jdbc.update(
                """
                UPDATE family_trips SET
                  title = ?, destination = ?, start_date = ?, end_date = ?, status = ?,
                  notes = ?, sensitivity_level = ?, completed_at = ?, updated_at = ?
                WHERE id = ? AND family_id = ?
                """,
                trip.title(),
                trip.destination(),
                trip.startDate(),
                trip.endDate(),
                trip.status(),
                trip.notes(),
                trip.sensitivityLevel(),
                timestamp(trip.completedAt()),
                Timestamp.from(trip.updatedAt()),
                trip.id(),
                trip.familyId());
        if (updated != 1) {
            throw new IllegalStateException("旅行更新失败");
        }
        replaceMembers(trip.id(), trip.memberIds());
        return findByIdAndFamilyId(trip.id(), trip.familyId())
                .orElseThrow(() -> new IllegalStateException("更新旅行后无法读取"));
    }

    public Optional<FamilyTripItineraryItem> findItineraryItem(Long itemId, Long tripId) {
        return jdbc.query(
                        "SELECT * FROM family_trip_itinerary_items WHERE id = ? AND trip_id = ?",
                        itineraryRowMapper,
                        itemId,
                        tripId)
                .stream()
                .findFirst();
    }

    public FamilyTripItineraryItem insertItineraryItem(FamilyTripItineraryItem item) {
        String sql = """
                INSERT INTO family_trip_itinerary_items (
                  trip_id, item_date, start_time, end_time, position, title,
                  location, notes, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, new String[] {"id"});
            bindItineraryItem(statement, item);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("创建行程后未返回主键");
        }
        return findItineraryItem(key.longValue(), item.tripId())
                .orElseThrow(() -> new IllegalStateException("创建行程后无法读取"));
    }

    public FamilyTripItineraryItem updateItineraryItem(FamilyTripItineraryItem item) {
        int updated = jdbc.update(
                """
                UPDATE family_trip_itinerary_items SET
                  item_date = ?, start_time = ?, end_time = ?, title = ?,
                  location = ?, notes = ?, updated_at = ?
                WHERE id = ? AND trip_id = ?
                """,
                item.itemDate(),
                item.startTime(),
                item.endTime(),
                item.title(),
                item.location(),
                item.notes(),
                Timestamp.from(item.updatedAt()),
                item.id(),
                item.tripId());
        if (updated != 1) {
            throw new IllegalStateException("行程更新失败");
        }
        return findItineraryItem(item.id(), item.tripId())
                .orElseThrow(() -> new IllegalStateException("更新行程后无法读取"));
    }

    public void deleteItineraryItem(Long itemId, Long tripId) {
        if (jdbc.update(
                        "DELETE FROM family_trip_itinerary_items WHERE id = ? AND trip_id = ?",
                        itemId,
                        tripId)
                != 1) {
            throw new IllegalStateException("行程删除失败");
        }
    }

    public int itineraryCount(Long tripId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM family_trip_itinerary_items WHERE trip_id = ?",
                Integer.class,
                tripId);
        return count == null ? 0 : count;
    }

    public int nextItineraryPosition(Long tripId) {
        Integer position = jdbc.queryForObject(
                "SELECT coalesce(max(position), -1) + 1 FROM family_trip_itinerary_items WHERE trip_id = ?",
                Integer.class,
                tripId);
        return position == null ? 0 : position;
    }

    public boolean hasItineraryOutsideRange(Long tripId, LocalDate startDate, LocalDate endDate) {
        Integer count = jdbc.queryForObject(
                """
                SELECT count(*) FROM family_trip_itinerary_items
                WHERE trip_id = ? AND (item_date < ? OR item_date > ?)
                """,
                Integer.class,
                tripId,
                startDate,
                endDate);
        return count != null && count > 0;
    }

    public Optional<Long> findTripIdByPreparationListId(Long listId) {
        return jdbc.queryForList(
                        "SELECT trip_id FROM family_trip_preparation_lists WHERE list_id = ?",
                        Long.class,
                        listId)
                .stream()
                .findFirst();
    }

    public void linkPreparationList(Long tripId, Long listId) {
        try {
            jdbc.update(
                    """
                    INSERT INTO family_trip_preparation_lists (trip_id, list_id)
                    VALUES (?, ?)
                    ON CONFLICT (trip_id, list_id) DO NOTHING
                    """,
                    tripId,
                    listId);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这张清单已关联其他旅行");
        }
    }

    public void unlinkPreparationList(Long tripId, Long listId) {
        jdbc.update(
                "DELETE FROM family_trip_preparation_lists WHERE trip_id = ? AND list_id = ?",
                tripId,
                listId);
    }

    private FamilyTrip withDetails(FamilyTrip trip) {
        List<Long> memberIds = jdbc.queryForList(
                "SELECT member_id FROM family_trip_members WHERE trip_id = ? ORDER BY member_id",
                Long.class,
                trip.id());
        List<FamilyTripItineraryItem> itinerary = jdbc.query(
                """
                SELECT * FROM family_trip_itinerary_items
                WHERE trip_id = ?
                ORDER BY item_date,
                  CASE WHEN start_time IS NULL THEN 1 ELSE 0 END,
                  start_time, position, id
                """,
                itineraryRowMapper,
                trip.id());
        List<FamilyTripPreparationList> preparationLists = jdbc.query(
                """
                SELECT
                  lists.id AS list_id,
                  lists.title,
                  lists.list_type,
                  lists.target_date,
                  lists.status,
                  lists.sensitivity_level,
                  count(items.id) FILTER (WHERE items.checked) AS completed_item_count,
                  count(items.id) AS total_item_count
                FROM family_trip_preparation_lists links
                JOIN family_lists lists ON lists.id = links.list_id
                LEFT JOIN family_list_items items ON items.list_id = lists.id
                WHERE links.trip_id = ?
                GROUP BY
                  links.created_at,
                  lists.id,
                  lists.title,
                  lists.list_type,
                  lists.target_date,
                  lists.status,
                  lists.sensitivity_level
                ORDER BY
                  CASE lists.status
                    WHEN 'active' THEN 0
                    WHEN 'completed' THEN 1
                    ELSE 2
                  END,
                  lists.target_date NULLS LAST,
                  links.created_at,
                  lists.id
                """,
                preparationListRowMapper,
                trip.id());
        return new FamilyTrip(
                trip.id(),
                trip.familyId(),
                trip.title(),
                trip.destination(),
                trip.startDate(),
                trip.endDate(),
                trip.status(),
                trip.notes(),
                trip.sensitivityLevel(),
                trip.completedAt(),
                trip.createdAt(),
                trip.updatedAt(),
                memberIds,
                itinerary,
                preparationLists);
    }

    private void replaceMembers(Long tripId, List<Long> memberIds) {
        jdbc.update("DELETE FROM family_trip_members WHERE trip_id = ?", tripId);
        for (Long memberId : memberIds) {
            jdbc.update(
                    "INSERT INTO family_trip_members (trip_id, member_id) VALUES (?, ?)",
                    tripId,
                    memberId);
        }
    }

    private static void bindTrip(PreparedStatement statement, FamilyTrip trip) throws java.sql.SQLException {
        statement.setObject(1, trip.familyId());
        statement.setString(2, trip.title());
        statement.setString(3, trip.destination());
        statement.setObject(4, trip.startDate());
        statement.setObject(5, trip.endDate());
        statement.setString(6, trip.status());
        statement.setString(7, trip.notes());
        statement.setString(8, trip.sensitivityLevel());
        statement.setTimestamp(9, timestamp(trip.completedAt()));
        statement.setTimestamp(10, Timestamp.from(trip.createdAt()));
        statement.setTimestamp(11, Timestamp.from(trip.updatedAt()));
    }

    private static void bindItineraryItem(
            PreparedStatement statement,
            FamilyTripItineraryItem item) throws java.sql.SQLException {
        statement.setObject(1, item.tripId());
        statement.setObject(2, item.itemDate());
        statement.setObject(3, item.startTime());
        statement.setObject(4, item.endTime());
        statement.setInt(5, item.position());
        statement.setString(6, item.title());
        statement.setString(7, item.location());
        statement.setString(8, item.notes());
        statement.setTimestamp(9, Timestamp.from(item.createdAt()));
        statement.setTimestamp(10, Timestamp.from(item.updatedAt()));
    }

    private static Timestamp timestamp(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }

    private static Instant nullableInstant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
