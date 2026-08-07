package com.familyos.ai;

import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Runtime cloud-AI permission, stored per family in `family_settings`. The
 * environment variable `familyos.ai.cloud-allowed` is only the initial
 * default: it seeds the row on first read. Afterwards the database value wins
 * and `updated_at` records when the user granted or withdrew consent.
 *
 * Reads go straight to the database on every call; AI entry points are
 * low-frequency, so no cache invalidation is needed.
 */
@Component
public class CloudPermission {

    private final JdbcTemplate jdbc;
    private final FamilyRepository families;
    private final boolean initialDefault;

    public CloudPermission(JdbcTemplate jdbc,
                           FamilyRepository families,
                           @Value("${familyos.ai.cloud-allowed:true}") boolean initialDefault) {
        this.jdbc = jdbc;
        this.families = families;
        this.initialDefault = initialDefault;
    }

    public boolean isAllowed() {
        Long familyId = families.single().id();
        Boolean stored = jdbc.query(
                "SELECT cloud_ai_allowed FROM family_settings WHERE family_id = ?",
                rs -> rs.next() ? rs.getBoolean(1) : null,
                familyId);
        if (stored != null) {
            return stored;
        }
        setAllowed(initialDefault);
        return initialDefault;
    }

    public void requireAllowed() {
        if (!isAllowed()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
    }

    public void setAllowed(boolean allowed) {
        Long familyId = families.single().id();
        jdbc.update(
                """
                INSERT INTO family_settings (family_id, cloud_ai_allowed)
                VALUES (?, ?)
                ON CONFLICT (family_id)
                DO UPDATE SET cloud_ai_allowed = EXCLUDED.cloud_ai_allowed, updated_at = now()
                """,
                familyId, allowed);
    }
}
