package com.familyos.timeline;

import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Read-only unified feed over existing family tables. No materialization:
 * every query is a UNION ALL projection, so the timeline can never drift
 * from the source data and needs no cloud AI.
 */
@Service
public class TimelineService {

    static final Set<String> ALL_TYPES = Set.of("journal", "memory", "trip", "report", "child_review");

    private static final String UNION_SQL = """
            SELECT * FROM (
              SELECT journal_date AS item_date, 'journal' AS item_type, id AS ref_id,
                     left(content, 80) AS title, content AS summary
              FROM daily_journals
              WHERE family_id = ?
              UNION ALL
              SELECT occurred_date, 'memory', id, title, content
              FROM family_memories
              WHERE family_id = ?
              UNION ALL
              SELECT start_date, 'trip', id, title || ' · ' || destination, notes
              FROM family_trips
              WHERE family_id = ?
              UNION ALL
              SELECT week_start, 'report', id,
                     '家庭周报 ' || week_start::text,
                     coalesce(left(narrative_json->>'summary', 120), '仅包含本地统计的周报')
              FROM family_weekly_reports
              WHERE family_id = ?
              UNION ALL
              SELECT review_date, 'child_review', id, left(summary, 80), summary
              FROM child_rule_reviews
              WHERE family_id = ?
            ) items
            """;

    private final JdbcTemplate jdbc;
    private final FamilyRepository families;

    public TimelineService(JdbcTemplate jdbc, FamilyRepository families) {
        this.jdbc = jdbc;
        this.families = families;
    }

    /**
     * The cursor is accepted as Object for backwards compatibility with the
     * package-level service tests and older callers that passed LocalDate.
     * HTTP callers receive and send the opaque String cursor emitted below.
     */
    public TimelinePage page(Object before, Set<String> types, int limit) {
        Long familyId = families.single().id();
        TimelineCursor cursor = TimelineCursor.parse(before);
        StringBuilder sql = new StringBuilder(UNION_SQL);
        sql.append("WHERE (item_date < ?");
        sql.append(" OR (item_date = ? AND (item_type > ?");
        sql.append(" OR (item_type = ? AND ref_id > ?))))");
        if (types != null && !types.isEmpty()) {
            String placeholders = types.stream().sorted().map(t -> "?")
                    .collect(java.util.stream.Collectors.joining(","));
            sql.append(" AND item_type IN (").append(placeholders).append(")");
        }
        sql.append(" ORDER BY item_date DESC, item_type, ref_id LIMIT ?");

        List<Object> params = new java.util.ArrayList<>(List.of(
                familyId,
                familyId,
                familyId,
                familyId,
                familyId,
                cursor.date(),
                cursor.date(),
                cursor.type(),
                cursor.type(),
                cursor.refId()));
        if (types != null && !types.isEmpty()) {
            params.addAll(types.stream().sorted().toList());
        }
        params.add(limit + 1);

        List<TimelineItem> rows = jdbc.query(
                sql.toString(),
                (rs, rowNum) -> new TimelineItem(
                        rs.getObject("item_date", LocalDate.class),
                        rs.getString("item_type"),
                        rs.getLong("ref_id"),
                        rs.getString("title"),
                        rs.getString("summary"),
                        hrefFor(rs.getString("item_type"), rs.getObject("item_date", LocalDate.class))),
                params.toArray());

        boolean hasMore = rows.size() > limit;
        List<TimelineItem> items = hasMore ? rows.subList(0, limit) : rows;
        String nextBefore = hasMore ? TimelineCursor.from(items.getLast()).encode() : null;
        return new TimelinePage(List.copyOf(items), nextBefore, hasMore);
    }

    private record TimelineCursor(LocalDate date, String type, long refId) {
        private static final String LEGACY_MAX_TYPE = "\uffff";

        private static TimelineCursor parse(Object value) {
            if (value == null) {
                return new TimelineCursor(LocalDate.now().plusDays(1), LEGACY_MAX_TYPE, Long.MAX_VALUE);
            }
            if (value instanceof LocalDate date) {
                return legacy(date);
            }
            if (!(value instanceof String raw) || raw.isBlank()) {
                throw invalid();
            }
            try {
                if (raw.length() == 10) {
                    return legacy(LocalDate.parse(raw));
                }
                String decoded = new String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8);
                String[] parts = decoded.split("\\|", -1);
                if (parts.length != 3 || !ALL_TYPES.contains(parts[1])) {
                    throw invalid();
                }
                return new TimelineCursor(LocalDate.parse(parts[0]), parts[1], Long.parseLong(parts[2]));
            } catch (BusinessException e) {
                throw e;
            } catch (RuntimeException e) {
                throw invalid();
            }
        }

        private static TimelineCursor legacy(LocalDate date) {
            // A date-only cursor keeps the historical exclusive-before behavior.
            return new TimelineCursor(date, LEGACY_MAX_TYPE, Long.MAX_VALUE);
        }

        private static TimelineCursor from(TimelineItem item) {
            return new TimelineCursor(item.date(), item.type(), item.refId());
        }

        private String encode() {
            String value = date + "|" + type + "|" + refId;
            return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
        }

        private static BusinessException invalid() {
            return new BusinessException(ErrorCode.VALIDATION_ERROR, "时间线游标无效");
        }
    }

    private static String hrefFor(String type, LocalDate date) {
        return switch (type) {
            case "journal" -> "/journal?date=" + date;
            case "memory" -> "/memory";
            case "trip" -> "/tasks?view=trips";
            case "report" -> "/report";
            case "child_review" -> "/child";
            default -> "/";
        };
    }

    public record TimelinePage(List<TimelineItem> items, String nextBefore, boolean hasMore) {}
}
