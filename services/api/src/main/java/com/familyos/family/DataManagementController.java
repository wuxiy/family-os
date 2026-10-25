package com.familyos.family;

import com.familyos.auth.OwnerPasswordChecker;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Family-level data management. Currently: irreversible deletion of all
 * family data, guarded by the owner password and a typed confirmation.
 */
@RestController
@RequestMapping("/api/v1/families/me")
public class DataManagementController {

    static final String CONFIRMATION_TEXT = "删除全部数据";

    private static final Logger log = LoggerFactory.getLogger(DataManagementController.class);

    /**
     * Child-before-parent order. Cyclic references between
     * child_rule_reviews and child_rule_experiments are nulled first.
     */
    private static final String[] DELETE_ORDER = {
            // C 端账号/身份/邀请/事件（引用 family_members，需先删除）。
            "family_activity_events",
            "family_invite_codes",
            "account_identities",
            "member_accounts",
            "child_weekly_rule_reviews",
            "child_regulation_reviews",
            "child_regulation_episodes",
            "child_decision_sessions",
            "child_rule_playbooks",
            "child_rule_experiments",
            "child_rule_reviews",
            "child_growth_entries",
            "child_growth_topics",
            "family_weekly_reports",
            "family_trip_preparation_lists",
            "family_trip_itinerary_items",
            "family_trip_members",
            "family_trips",
            "family_list_items",
            "family_list_templates",
            "family_lists",
            "family_tasks",
            "family_memories",
            "memory_candidates",
            "ai_suggestions",
            "ai_summaries",
            "daily_journals",
            "family_members",
            "family_settings"
    };

    private final JdbcTemplate jdbc;
    private final OwnerPasswordChecker passwordChecker;

    public DataManagementController(JdbcTemplate jdbc, OwnerPasswordChecker passwordChecker) {
        this.jdbc = jdbc;
        this.passwordChecker = passwordChecker;
    }

    @PostMapping("/data-deletion")
    @Transactional
    public DeletionResult deleteAllData(@Valid @RequestBody DataDeletionRequest request) {
        if (!passwordChecker.matches(request.password())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "密码错误");
        }
        if (!CONFIRMATION_TEXT.equals(request.confirmation())) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR, "请输入确认文本：" + CONFIRMATION_TEXT);
        }

        log.warn("Full family data deletion confirmed and starting");
        // Break the reviews <-> experiments foreign-key cycle before deleting.
        jdbc.update("UPDATE child_rule_experiments SET created_from_review_id = NULL");
        jdbc.update("UPDATE child_rule_reviews SET experiment_id = NULL");
        for (String table : DELETE_ORDER) {
            jdbc.update("DELETE FROM " + table);
        }
        log.warn("Full family data deletion completed");
        return new DeletionResult(true);
    }

    public record DataDeletionRequest(@NotBlank String password, @NotBlank String confirmation) {}

    public record DeletionResult(boolean deleted) {}
}
