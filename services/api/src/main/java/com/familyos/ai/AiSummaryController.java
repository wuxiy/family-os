package com.familyos.ai;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.familyos.family.FamilyRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.CandidateRepository;
import com.familyos.memory.MemoryCandidate;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import com.familyos.task.FamilyTask;
import com.familyos.task.TaskRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/summaries")
public class AiSummaryController {
    private final FamilyCoachService coach;
    private final AiSummaryRepository summaries;
    private final SuggestionRepository suggestions;
    private final CandidateRepository candidates;
    private final FamilyRepository families;
    private final TaskRepository tasks;

    public AiSummaryController(
            FamilyCoachService coach,
            AiSummaryRepository summaries,
            SuggestionRepository suggestions,
            CandidateRepository candidates,
            FamilyRepository families,
            TaskRepository tasks) {
        this.coach = coach;
        this.summaries = summaries;
        this.suggestions = suggestions;
        this.candidates = candidates;
        this.families = families;
        this.tasks = tasks;
    }

    public record SummaryRequest(@JsonAlias("journal_date") LocalDate journalDate) {}

    public record SummaryView(
            LocalDate journalDate,
            DailySummaryOutput summary,
            SummaryMeta meta,
            boolean stale,
            AiSuggestion suggestion,
            String sourceTaskStatus,
            List<MemoryCandidate> candidates) {}

    public record SummaryMeta(
            Long id,
            String modelProvider,
            String modelName,
            String promptVersion,
            Instant createdAt,
            Instant updatedAt) {}

    @GetMapping
    public SummaryView get(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long familyId = families.single().id();
        AiSummary summary = summaries.findByFamilyIdAndJournalDate(familyId, date).orElse(null);
        AiSuggestion suggestion = summary == null
                ? null
                : latestSuggestionForSummary(summary);
        List<MemoryCandidate> pendingCandidates = summary == null
                ? List.of()
                : candidates.findBySourceSummaryIdAndStatus(summary.id(), "pending");
        return new SummaryView(
                date,
                summary == null ? null : summary.output(),
                summary == null ? null : meta(summary),
                summary != null && summary.stale(),
                suggestion,
                suggestion == null ? null : tasks.findByFamilyIdAndSource(familyId, "ai_suggestion", suggestion.id())
                        .map(FamilyTask::status).orElse(null),
                pendingCandidates);
    }

    @PostMapping
    public SummaryResult generate(@RequestBody SummaryRequest req) {
        if (req == null || req.journalDate() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "journal_date 不能为空");
        }
        return coach.generateSummary(families.single().id(), req.journalDate());
    }

    @DeleteMapping
    @Transactional
    public void delete(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long familyId = families.single().id();
        summaries.findByFamilyIdAndJournalDate(familyId, date).ifPresent(summary -> {
            if (!candidates.findBySourceSummaryIdAndStatus(summary.id(), "confirmed").isEmpty()
                    || !candidates.findBySourceSummaryIdAndStatus(summary.id(), "rejected").isEmpty()) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "当天总结已有候选处理记录，不能删除");
            }
            if (suggestions.findBySourceSummaryId(summary.id()).stream().anyMatch(AiSummaryController::hasFeedback)) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "当天总结已有建议反馈，不能删除");
            }
            suggestions.deleteBySourceSummaryId(summary.id());
            candidates.deletePendingBySourceSummaryId(summary.id());
            summaries.deleteById(summary.id());
        });
    }

    private static SummaryMeta meta(AiSummary summary) {
        return new SummaryMeta(
                summary.id(),
                summary.modelProvider(),
                summary.modelName(),
                summary.promptVersion(),
            summary.createdAt(),
            summary.updatedAt());
    }

    private AiSuggestion latestSuggestionForSummary(AiSummary summary) {
        return suggestions.findBySourceSummaryId(summary.id()).stream()
                .max(Comparator.comparing(AiSuggestion::createdAt))
                .orElse(null);
    }

    private static boolean hasFeedback(AiSuggestion suggestion) {
        return !"pending".equals(suggestion.status())
                || suggestion.feedbackScore() != null
                || (suggestion.feedbackNote() != null && !suggestion.feedbackNote().isBlank());
    }
}
