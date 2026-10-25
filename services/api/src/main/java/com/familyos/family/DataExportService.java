package com.familyos.family;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.sql.Array;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Full-family JSON export: every table's rows in one document. Table order is
 * parent-first for readability; values are converted to portable JSON types
 * (pg arrays -> lists, jsonb -> parsed JSON, timestamps/dates -> ISO strings).
 */
@Service
public class DataExportService {

    /** Parent-first table order; covers every business table plus settings. */
    static final List<String> EXPORT_TABLES = List.of(
            "families",
            "family_settings",
            "family_members",
            // C 端账号/身份/邀请/事件；表内只含摘要与最小引用，无明文邀请码或密钥。
            "member_accounts",
            "account_identities",
            "family_invite_codes",
            "family_activity_events",
            "daily_journals",
            "ai_summaries",
            "ai_suggestions",
            "memory_candidates",
            "family_memories",
            "family_tasks",
            "family_lists",
            "family_list_items",
            "family_list_templates",
            "family_trips",
            "family_trip_members",
            "family_trip_itinerary_items",
            "family_trip_preparation_lists",
            "child_growth_topics",
            "child_growth_entries",
            "child_rule_reviews",
            "child_rule_experiments",
            "child_rule_playbooks",
            "child_weekly_rule_reviews",
            "child_regulation_episodes",
            "child_regulation_reviews",
            "child_decision_sessions",
            "family_weekly_reports");

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public DataExportService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public String exportFullJson() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", 1);
        root.put("exportedAt", Instant.now().toString());
        Map<String, Object> tables = new LinkedHashMap<>();
        for (String table : EXPORT_TABLES) {
            List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM " + table).stream()
                    .map(this::convertRow)
                    .toList();
            tables.put(table, rows);
        }
        root.put("tables", tables);
        try {
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "导出序列化失败");
        }
    }

    private Map<String, Object> convertRow(Map<String, Object> row) {
        Map<String, Object> converted = new LinkedHashMap<>();
        row.forEach((key, value) -> converted.put(key, convertValue(value)));
        return converted;
    }

    private Object convertValue(Object value) {
        try {
            if (value instanceof Array array) {
                Object[] elements = (Object[]) array.getArray();
                List<Object> list = new ArrayList<>(elements.length);
                for (Object element : elements) {
                    list.add(convertValue(element));
                }
                return list;
            }
            if (value instanceof PGobject pgObject && "jsonb".equals(pgObject.getType())) {
                JsonNode parsed = objectMapper.readTree(pgObject.getValue());
                return objectMapper.treeToValue(parsed, Object.class);
            }
            if (value instanceof Timestamp timestamp) {
                return timestamp.toInstant().toString();
            }
            if (value instanceof Date date) {
                return date.toLocalDate().toString();
            }
            return value;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "导出数据转换失败");
        }
    }
}
