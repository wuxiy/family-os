package com.familyos.journal;

import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/suggestions")
public class SuggestionController {
    private static final int FEEDBACK_NOTE_MAX_LENGTH = 500;
    private static final Set<String> STATUSES = Set.of("pending", "done", "skipped");

    private final SuggestionRepository suggestions;
    private final FamilyRepository families;
    private final Clock clock;

    public SuggestionController(SuggestionRepository suggestions, FamilyRepository families, Clock clock) {
        this.suggestions = suggestions;
        this.families = families;
        this.clock = clock;
    }

    @GetMapping
    public AiSuggestion forDate(
            @RequestParam(name = "for_date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate forDate,
            @RequestParam(name = "forDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate forDateAlias) {
        var family = families.single();
        LocalDate requestedDate = forDate != null ? forDate : forDateAlias;
        LocalDate queryDate = requestedDate != null
                ? requestedDate
                : LocalDate.now(clock.withZone(familyZone(family.timezone())));
        return suggestions.findFirstByFamilyIdAndForDateOrderByCreatedAtDesc(family.id(), queryDate).orElse(null);
    }

    @PatchMapping("/{id}")
    public AiSuggestion feedback(@PathVariable Long id, @RequestBody FeedbackRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "反馈内容不能为空");
        }
        AiSuggestion existing = suggestions.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "建议不存在"));
        String status = req.status() == null ? existing.status() : validateStatus(req.status());
        Integer feedbackScore = req.feedbackScore() == null ? existing.feedbackScore() : validateScore(req.feedbackScore());
        String feedbackNote = req.feedbackNote() == null
                ? existing.feedbackNote()
                : optionalText(req.feedbackNote(), FEEDBACK_NOTE_MAX_LENGTH, "反馈备注最多 500 字");
        if ("pending".equals(status) && (feedbackScore != null || feedbackNote != null)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "待执行状态不能填写反馈");
        }
        if (("done".equals(status) || "skipped".equals(status)) && feedbackScore == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "标记执行状态时必须选择有用度");
        }
        AiSuggestion updated = new AiSuggestion(
                existing.id(), existing.familyId(), existing.sourceSummaryId(), existing.forDate(),
                existing.title(), existing.reason(), existing.steps(), existing.suggestedWords(),
                status,
                feedbackScore,
                feedbackNote,
                existing.createdAt(), Instant.now(clock));
        return suggestions.save(updated);
    }

    private static ZoneId familyZone(String timezone) {
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private static String validateStatus(String status) {
        String normalized = status == null ? "" : status.trim();
        if (!STATUSES.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "建议状态无效");
        }
        return normalized;
    }

    private static Integer validateScore(Integer score) {
        if (score < 1 || score > 5) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "有用度必须在 1-5 之间");
        }
        return score;
    }

    private static String optionalText(String value, int maxLength, String message) {
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return trimmed;
    }
}
