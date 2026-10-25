package com.familyos.search;

import com.familyos.family.FamilyRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Application-layer ILIKE search over existing family tables (same
 * approach as the P1.7 evidence lookup: no pgvector, no new indexes).
 * Read-only and scoped to the single family; archived objects and
 * pending memory candidates are never searched.
 */
@Service
public class SearchService {

    static final Map<String, String> TYPE_BRANCHES = new LinkedHashMap<>();

    private static final String TASK_BRANCH = """
            SELECT 'task' AS item_type, id, title AS raw_title,
                   left(coalesce(description, ''), 160) AS snippet,
                   due_date::text AS item_date, sensitivity_level
            FROM family_tasks
            WHERE family_id = ? AND status <> 'archived'
              AND (title ILIKE ? ESCAPE '\\' OR coalesce(description, '') ILIKE ? ESCAPE '\\')
            """;

    private static final String LIST_BRANCH = """
            SELECT 'list' AS item_type, fl.id, fl.title AS raw_title,
                   left(match.content, 160) AS snippet,
                   fl.target_date::text AS item_date, fl.sensitivity_level
            FROM family_lists fl
            LEFT JOIN LATERAL (
                SELECT fli.content FROM family_list_items fli
                WHERE fli.list_id = fl.id AND fli.content ILIKE ? ESCAPE '\\'
                ORDER BY fli.position LIMIT 1
            ) match ON true
            WHERE fl.family_id = ? AND fl.status <> 'archived'
              AND (fl.title ILIKE ? ESCAPE '\\' OR match.content IS NOT NULL)
            """;

    private static final String TRIP_BRANCH = """
            SELECT 'trip' AS item_type, id, title || ' · ' || destination AS raw_title,
                   left(coalesce(notes, ''), 160) AS snippet,
                   start_date::text AS item_date, sensitivity_level
            FROM family_trips
            WHERE family_id = ? AND status <> 'archived'
              AND (title ILIKE ? ESCAPE '\\' OR destination ILIKE ? ESCAPE '\\' OR coalesce(notes, '') ILIKE ? ESCAPE '\\')
            """;

    private static final String MEMORY_BRANCH = """
            SELECT 'memory' AS item_type, id, title AS raw_title,
                   left(content, 160) AS snippet,
                   occurred_date::text AS item_date, sensitivity_level
            FROM family_memories
            WHERE family_id = ? AND (title ILIKE ? ESCAPE '\\' OR content ILIKE ? ESCAPE '\\')
            """;

    private static final String JOURNAL_BRANCH = """
            SELECT 'journal' AS item_type, id,
                   CASE WHEN sensitivity_level = 'sensitive' THEN NULL ELSE left(content, 60) END AS raw_title,
                   CASE WHEN sensitivity_level = 'sensitive' THEN NULL ELSE left(content, 160) END AS snippet,
                   journal_date::text AS item_date, sensitivity_level
            FROM daily_journals
            WHERE family_id = ? AND content ILIKE ? ESCAPE '\\'
            """;

    static {
        TYPE_BRANCHES.put("task", TASK_BRANCH);
        TYPE_BRANCHES.put("list", LIST_BRANCH);
        TYPE_BRANCHES.put("trip", TRIP_BRANCH);
        TYPE_BRANCHES.put("memory", MEMORY_BRANCH);
        TYPE_BRANCHES.put("journal", JOURNAL_BRANCH);
    }

    private final JdbcTemplate jdbc;
    private final FamilyRepository families;

    public SearchService(JdbcTemplate jdbc, FamilyRepository families) {
        this.jdbc = jdbc;
        this.families = families;
    }

    public SearchResponse search(String query, List<String> types, int limit) {
        String trimmed = query.strip();
        String pattern = "%" + escapeLike(trimmed) + "%";
        List<String> activeTypes = types.isEmpty() ? List.copyOf(TYPE_BRANCHES.keySet()) : types;
        Long familyId = families.single().id();

        StringBuilder sql = new StringBuilder("SELECT * FROM (");
        List<Object> params = new ArrayList<>();
        for (int index = 0; index < activeTypes.size(); index++) {
            String type = activeTypes.get(index);
            if (index > 0) {
                sql.append(" UNION ALL ");
            }
            sql.append(TYPE_BRANCHES.get(type));
            switch (type) {
                case "task" -> params.addAll(List.of(familyId, pattern, pattern));
                case "list" -> params.addAll(List.of(pattern, familyId, pattern));
                case "trip" -> params.addAll(List.of(familyId, pattern, pattern, pattern));
                case "memory" -> params.addAll(List.of(familyId, pattern, pattern));
                case "journal" -> {
                    params.add(familyId);
                    params.add(pattern);
                }
                default -> throw new IllegalStateException("Unexpected search type: " + type);
            }
        }
        sql.append(") hits ORDER BY item_date DESC NULLS LAST, id DESC LIMIT ?");
        params.add(limit);

        List<SearchItem> items = jdbc.query(sql.toString(), (rs, rowNum) -> new SearchItem(
                rs.getString("item_type"),
                rs.getLong("id"),
                rs.getString("raw_title"),
                rs.getString("snippet"),
                rs.getString("item_date"),
                rs.getString("sensitivity_level")), params.toArray());

        return new SearchResponse(trimmed, items);
    }

    /** ILIKE wildcards in user input must match literally. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
