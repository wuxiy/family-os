package com.familyos.task;

import com.familyos.child.ChildReviewRepository;
import com.familyos.child.ChildRuleReview;
import com.familyos.child.ChildRegulationReview;
import com.familyos.child.ChildRegulationReviewRepository;
import com.familyos.child.ChildWeeklyReviewRepository;
import com.familyos.child.ChildWeeklyRuleReview;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.SuggestionRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int DESCRIPTION_MAX_LENGTH = 2000;
    private static final int FEEDBACK_NOTE_MAX_LENGTH = 500;
    private static final Set<String> STATUSES = Set.of("pending", "done", "skipped", "archived");
    private static final Set<String> MUTABLE_STATUSES = Set.of("pending", "archived");
    private static final Set<String> SOURCE_TYPES = Set.of(
            "ai_suggestion", "ai_inbox", "manual", "child_rule_review", "child_weekly_rule_review", "child_regulation_review");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");
    private static final Set<String> SCOPES = Set.of("today", "overdue", "pending", "completed");

    private final TaskRepository tasks;
    private final MemberRepository members;
    private final FamilyRepository families;
    private final SuggestionRepository suggestions;
    private final ChildReviewRepository childReviews;
    private final ChildWeeklyReviewRepository childWeeklyReviews;
    private final ChildRegulationReviewRepository childRegulationReviews;
    private final Clock clock;

    @Autowired
    public TaskService(
            TaskRepository tasks,
            MemberRepository members,
            FamilyRepository families,
            SuggestionRepository suggestions,
            ChildReviewRepository childReviews,
            ChildWeeklyReviewRepository childWeeklyReviews,
            ChildRegulationReviewRepository childRegulationReviews,
            Clock clock) {
        this.tasks = tasks;
        this.members = members;
        this.families = families;
        this.suggestions = suggestions;
        this.childReviews = childReviews;
        this.childWeeklyReviews = childWeeklyReviews;
        this.childRegulationReviews = childRegulationReviews;
        this.clock = clock;
    }

    // Keeps the focused service tests independent while production wiring uses the full constructor.
    TaskService(
            TaskRepository tasks,
            MemberRepository members,
            FamilyRepository families,
            SuggestionRepository suggestions,
            ChildReviewRepository childReviews,
            ChildWeeklyReviewRepository childWeeklyReviews,
            Clock clock) {
        this(tasks, members, families, suggestions, childReviews, childWeeklyReviews, null, clock);
    }

    public List<FamilyTask> list(Long familyId, String scope, String status, LocalDate date) {
        if (scope != null && !scope.isBlank()) {
            if (status != null || date != null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "scope 不能和 status 或 date 同时使用");
            }
            return listScope(familyId, scope);
        }
        String normalizedStatus = status == null || status.isBlank()
                ? null
                : validateEnum(status, STATUSES, "任务状态无效");
        return tasks.findByFamilyId(familyId, normalizedStatus, date);
    }

    public FamilyTask find(Long familyId, Long id) {
        return requireTask(familyId, id);
    }

    @Transactional
    public FamilyTask create(Long familyId, TaskRequest req) {
        requireRequest(req);
        String sourceType = normalizeEnum(req.sourceType(), SOURCE_TYPES, "manual", "任务来源无效");
        Long sourceId = validateSource(familyId, sourceType, req.sourceId());
        Long assignedMemberId = validateAssignedMember(familyId, req.assignedMemberId());
        Instant now = Instant.now(clock);
        FamilyTask task = new FamilyTask(
                null,
                familyId,
                requiredText(req.title(), "任务标题不能为空", TITLE_MAX_LENGTH, "任务标题最多 120 字"),
                optionalText(req.description(), DESCRIPTION_MAX_LENGTH, "任务描述最多 2000 字"),
                assignedMemberId,
                req.dueDate(),
                req.dueTime(),
                "pending",
                sourceType,
                sourceId,
                normalizeEnum(req.sensitivityLevel(), SENSITIVITIES, "normal", "敏感等级无效"),
                null,
                null,
                now,
                now);
        FamilyTask saved = tasks.insert(task);
        if ("child_rule_review".equals(saved.sourceType()) && saved.sourceId() != null) {
            childReviews.attachTask(familyId, saved.sourceId(), saved.id());
        }
        if ("child_weekly_rule_review".equals(saved.sourceType()) && saved.sourceId() != null) {
            childWeeklyReviews.attachTask(familyId, saved.sourceId(), saved.id());
        }
        if ("child_regulation_review".equals(saved.sourceType()) && saved.sourceId() != null) {
            childRegulationReviews.attachTask(familyId, saved.sourceId(), saved.id());
        }
        return saved;
    }

    @Transactional
    public FamilyTask update(Long familyId, Long id, TaskPatchRequest req) {
        requirePatchRequest(req);
        FamilyTask existing = requireTask(familyId, id);
        if (!MUTABLE_STATUSES.contains(existing.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "已完成或跳过的任务不能直接编辑");
        }
        Long assignedMemberId = req.assignedMemberId() == null
                ? existing.assignedMemberId()
                : validateAssignedMember(familyId, req.assignedMemberId());
        FamilyTask updated = new FamilyTask(
                existing.id(),
                existing.familyId(),
                req.title() == null
                        ? existing.title()
                        : requiredText(req.title(), "任务标题不能为空", TITLE_MAX_LENGTH, "任务标题最多 120 字"),
                req.description() == null
                        ? existing.description()
                        : optionalText(req.description(), DESCRIPTION_MAX_LENGTH, "任务描述最多 2000 字"),
                assignedMemberId,
                req.dueDate() == null ? existing.dueDate() : req.dueDate(),
                req.dueTime() == null ? existing.dueTime() : req.dueTime(),
                existing.status(),
                existing.sourceType(),
                existing.sourceId(),
                req.sensitivityLevel() == null
                        ? existing.sensitivityLevel()
                        : validateEnum(req.sensitivityLevel(), SENSITIVITIES, "敏感等级无效"),
                existing.feedbackScore(),
                existing.feedbackNote(),
                existing.createdAt(),
                Instant.now(clock));
        return tasks.update(updated);
    }

    @Transactional
    public FamilyTask complete(Long familyId, Long id, TaskFeedbackRequest req) {
        return finish(familyId, id, "done", req);
    }

    @Transactional
    public FamilyTask skip(Long familyId, Long id, TaskFeedbackRequest req) {
        return finish(familyId, id, "skipped", req);
    }

    @Transactional
    public FamilyTask archive(Long familyId, Long id) {
        FamilyTask existing = requireTask(familyId, id);
        FamilyTask updated = new FamilyTask(
                existing.id(),
                existing.familyId(),
                existing.title(),
                existing.description(),
                existing.assignedMemberId(),
                existing.dueDate(),
                existing.dueTime(),
                "archived",
                existing.sourceType(),
                existing.sourceId(),
                existing.sensitivityLevel(),
                existing.feedbackScore(),
                existing.feedbackNote(),
                existing.createdAt(),
                Instant.now(clock));
        return tasks.update(updated);
    }

    private List<FamilyTask> listScope(Long familyId, String scope) {
        String normalized = validateEnum(scope, SCOPES, "任务范围无效");
        LocalDate today = familyToday(familyId);
        return switch (normalized) {
            case "today" -> tasks.findTodayPending(familyId, today);
            case "overdue" -> tasks.findOverduePending(familyId, today);
            case "pending" -> tasks.findPending(familyId);
            case "completed" -> tasks.findCompleted(familyId);
            default -> throw new BusinessException(ErrorCode.VALIDATION_ERROR, "任务范围无效");
        };
    }

    private FamilyTask finish(Long familyId, Long id, String status, TaskFeedbackRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "完成或跳过任务时必须选择有用度");
        }
        Integer feedbackScore = validateFeedbackScore(req.feedbackScore());
        String feedbackNote = optionalText(req.feedbackNote(), FEEDBACK_NOTE_MAX_LENGTH, "反馈备注最多 500 字");
        FamilyTask existing = requireTask(familyId, id);
        if ("archived".equals(existing.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "已归档任务不能更新状态");
        }
        Instant now = Instant.now(clock);
        FamilyTask updated = new FamilyTask(
                existing.id(),
                existing.familyId(),
                existing.title(),
                existing.description(),
                existing.assignedMemberId(),
                existing.dueDate(),
                existing.dueTime(),
                status,
                existing.sourceType(),
                existing.sourceId(),
                existing.sensitivityLevel(),
                feedbackScore,
                feedbackNote,
                existing.createdAt(),
                now);
        syncSuggestionIfNeeded(updated, now);
        return tasks.update(updated);
    }

    private void syncSuggestionIfNeeded(FamilyTask task, Instant now) {
        if (!"ai_suggestion".equals(task.sourceType()) || task.sourceId() == null) {
            return;
        }
        AiSuggestion source = requireSuggestion(task.familyId(), task.sourceId());
        suggestions.save(new AiSuggestion(
                source.id(),
                source.familyId(),
                source.sourceSummaryId(),
                source.forDate(),
                source.title(),
                source.reason(),
                source.steps(),
                source.suggestedWords(),
                task.status(),
                task.feedbackScore(),
                task.feedbackNote(),
                source.createdAt(),
                now));
    }

    private Long validateSource(Long familyId, String sourceType, Long sourceId) {
        if ("manual".equals(sourceType)) {
            if (sourceId != null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "手动任务不能带来源 ID");
            }
            return null;
        }
        if ("ai_inbox".equals(sourceType)) {
            if (sourceId != null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "AI Inbox 任务不能带来源 ID");
            }
            return null;
        }
        if ("child_rule_review".equals(sourceType)) {
            if (sourceId == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "来源复盘不能为空");
            }
            ChildRuleReview review = childReviews.findByIdAndFamilyId(sourceId, familyId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "来源复盘不存在"));
            if (review.taskId() != null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次复盘已转为任务");
            }
            tasks.findByFamilyIdAndSource(familyId, "child_rule_review", sourceId)
                    .ifPresent(existing -> {
                        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次复盘已转为任务");
                    });
            return sourceId;
        }
        if ("child_weekly_rule_review".equals(sourceType)) {
            if (sourceId == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "来源每周复盘不能为空");
            }
            ChildWeeklyRuleReview review = childWeeklyReviews.findByIdAndFamilyId(sourceId, familyId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "来源每周复盘不存在"));
            if (review.taskId() != null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次每周复盘已转为任务");
            }
            tasks.findByFamilyIdAndSource(familyId, "child_weekly_rule_review", sourceId)
                    .ifPresent(existing -> {
                        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次每周复盘已转为任务");
                    });
            return sourceId;
        }
        if ("child_regulation_review".equals(sourceType)) {
            if (childRegulationReviews == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪共调任务来源不可用");
            }
            if (sourceId == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "来源共调复盘不能为空");
            }
            ChildRegulationReview review = childRegulationReviews.findByIdAndFamilyId(sourceId, familyId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "来源共调复盘不存在"));
            if (review.taskId() != null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次共调复盘已转为任务");
            }
            tasks.findByFamilyIdAndSource(familyId, "child_regulation_review", sourceId)
                    .ifPresent(existing -> {
                        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次共调复盘已转为任务");
                    });
            return sourceId;
        }
        if (sourceId == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "来源建议不能为空");
        }
        requireSuggestion(familyId, sourceId);
        tasks.findByFamilyIdAndSource(familyId, "ai_suggestion", sourceId)
                .ifPresent(existing -> {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这条建议已转为任务");
                });
        return sourceId;
    }

    private AiSuggestion requireSuggestion(Long familyId, Long sourceId) {
        AiSuggestion source = suggestions.findById(sourceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "来源建议不存在"));
        if (!familyId.equals(source.familyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "来源建议不存在");
        }
        return source;
    }

    private FamilyTask requireTask(Long familyId, Long id) {
        return tasks.findByIdAndFamilyId(id, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
    }

    private Long validateAssignedMember(Long familyId, Long assignedMemberId) {
        if (assignedMemberId == null) {
            return null;
        }
        boolean exists = members.findByFamilyId(familyId).stream()
                .map(Member::id)
                .anyMatch(assignedMemberId::equals);
        if (!exists) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "负责成员不属于当前家庭");
        }
        return assignedMemberId;
    }

    private LocalDate familyToday(Long familyId) {
        Family family = families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
        try {
            return LocalDate.now(clock.withZone(ZoneId.of(family.timezone())));
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private static void requireRequest(TaskRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "任务内容不能为空");
        }
    }

    private static void requirePatchRequest(TaskPatchRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "任务内容不能为空");
        }
    }

    private static Integer validateFeedbackScore(Integer score) {
        if (score == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "完成或跳过任务时必须选择有用度");
        }
        if (score < 1 || score > 5) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "有用度必须在 1-5 之间");
        }
        return score;
    }

    private static String requiredText(String value, String blankMessage, int maxLength, String longMessage) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, blankMessage);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return trimmed;
    }

    private static String optionalText(String value, int maxLength, String longMessage) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return trimmed;
    }

    private static String normalizeEnum(String value, Set<String> allowed, String fallback, String message) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return validateEnum(value, allowed, message);
    }

    private static String validateEnum(String value, Set<String> allowed, String message) {
        String normalized = value == null ? "" : value.trim();
        if (!allowed.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return normalized;
    }
}
