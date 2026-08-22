package com.familyos.memory;

import com.familyos.activity.ActivityEventService;
import com.familyos.activity.ActorRef;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemoryService {
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int CONTENT_MAX_LENGTH = 2000;
    private static final Set<String> PATCHABLE_STATUSES = Set.of("pending", "rejected");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");

    private final CandidateRepository candidates;
    private final MemoryRepository memories;
    private final FamilyRepository families;
    private final Clock clock;
    private final ActivityEventService events;

    public MemoryService(CandidateRepository candidates, MemoryRepository memories, FamilyRepository families, Clock clock) {
        this(candidates, memories, families, clock, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public MemoryService(CandidateRepository candidates, MemoryRepository memories, FamilyRepository families,
            Clock clock, ActivityEventService events) {
        this.candidates = candidates;
        this.memories = memories;
        this.families = families;
        this.clock = clock;
        this.events = events;
    }

    @Transactional
    public FamilyMemory confirm(Long candidateId) {
        return confirm(candidateId, false);
    }

    @Transactional
    public FamilyMemory confirm(Long candidateId, boolean sensitiveConfirmed) {
        return confirm(candidateId, sensitiveConfirmed, ActorRef.owner());
    }

    @Transactional
    public FamilyMemory confirm(Long candidateId, boolean sensitiveConfirmed, ActorRef actor) {
        MemoryCandidate candidate = candidates.findById(candidateId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "候选不存在"));
        if ("confirmed".equals(candidate.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "候选已确认");
        }
        if ("rejected".equals(candidate.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "候选已拒绝");
        }
        if ("sensitive".equals(candidate.sensitivityLevel()) && !sensitiveConfirmed) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "敏感候选需要二次确认");
        }

        Instant now = Instant.now(clock);
        FamilyMemory memory = memories.save(new FamilyMemory(null, candidate.familyId(), candidate.id(),
                candidate.title(), candidate.content(), List.of(), candidate.journalDate(),
                candidate.sensitivityLevel(), now, now));

        candidates.save(new MemoryCandidate(candidate.id(), candidate.familyId(), candidate.sourceSummaryId(),
                candidate.sourceType(), candidate.sourceId(),
                candidate.journalDate(), candidate.sourceJournalIds(), candidate.title(), candidate.content(),
                candidate.reason(), candidate.sensitivityLevel(), "confirmed", candidate.createdAt(), now));
        recordCandidateEvent(candidate.familyId(), actor, "memory_candidate.confirmed", candidate.id(),
                candidate.sensitivityLevel());
        return memory;
    }

    @Transactional
    public MemoryCandidate patch(Long id, CandidatePatchRequest req) {
        return patch(id, req, ActorRef.owner());
    }

    @Transactional
    public MemoryCandidate patch(Long id, CandidatePatchRequest req, ActorRef actor) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "候选更新内容不能为空");
        }
        MemoryCandidate candidate = candidates.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "候选不存在"));
        if (!"pending".equals(candidate.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "候选已处理，不能编辑");
        }
        String status = req.status() == null ? candidate.status() : validatePatchStatus(req.status());
        String title = req.title() == null
                ? candidate.title()
                : requiredText(req.title(), "候选标题不能为空", TITLE_MAX_LENGTH, "候选标题最多 120 字");
        String content = req.content() == null
                ? candidate.content()
                : requiredText(req.content(), "候选内容不能为空", CONTENT_MAX_LENGTH, "候选内容最多 2000 字");
        MemoryCandidate saved = candidates.save(new MemoryCandidate(candidate.id(), candidate.familyId(), candidate.sourceSummaryId(),
                candidate.sourceType(), candidate.sourceId(),
                candidate.journalDate(), candidate.sourceJournalIds(),
                title,
                content,
                candidate.reason(), candidate.sensitivityLevel(), status,
                candidate.createdAt(), Instant.now(clock)));
        if ("rejected".equals(status)) {
            recordCandidateEvent(candidate.familyId(), actor, "memory_candidate.rejected", candidate.id(),
                    candidate.sensitivityLevel());
        }
        return saved;
    }

    private void recordCandidateEvent(Long familyId, ActorRef actor, String eventType, Long candidateId,
            String sensitivityLevel) {
        if (events == null) {
            return;
        }
        events.record(familyId, actor, eventType, "memory_candidate", candidateId,
                sensitivityLevel == null ? Map.of() : Map.of("sensitivityLevel", sensitivityLevel));
    }

    @Transactional
    public FamilyMemory updateMemory(Long id, MemoryUpdateRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭记忆更新内容不能为空");
        }
        FamilyMemory memory = memories.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭记忆不存在"));
        String title = req.title() == null
                ? memory.title()
                : requiredText(req.title(), "标题和内容不能为空", TITLE_MAX_LENGTH, "标题最多 120 字");
        String content = req.content() == null
                ? memory.content()
                : requiredText(req.content(), "标题和内容不能为空", CONTENT_MAX_LENGTH, "内容最多 2000 字");
        String sensitivity = req.sensitivityLevel() == null ? memory.sensitivityLevel() : validateSensitivity(req.sensitivityLevel());
        LocalDate occurredDate = req.occurredDate() == null
                ? memory.occurredDate()
                : validateOccurredDate(req.occurredDate(), familyToday(memory.familyId()));
        return memories.save(new FamilyMemory(
                memory.id(),
                memory.familyId(),
                memory.sourceCandidateId(),
                title,
                content,
                req.tags() == null ? memory.tags() : normalizedTags(req.tags()),
                occurredDate,
                sensitivity,
                memory.createdAt(),
                Instant.now(clock)));
    }

    @Transactional
    public void deleteMemory(Long id) {
        if (memories.findById(id).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "家庭记忆不存在");
        }
        memories.deleteById(id);
    }

    private static String validatePatchStatus(String status) {
        String normalized = status == null ? "" : status.trim();
        if (!PATCHABLE_STATUSES.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "候选状态只能改为 pending 或 rejected");
        }
        return normalized;
    }

    private static String validateSensitivity(String sensitivity) {
        String normalized = sensitivity == null ? "" : sensitivity.trim();
        if (!SENSITIVITIES.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "敏感等级无效");
        }
        return normalized;
    }

    private LocalDate validateOccurredDate(LocalDate occurredDate, LocalDate today) {
        if (occurredDate.isAfter(today)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "发生日期不能晚于今天");
        }
        return occurredDate;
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

    private static String requiredText(String value, String blankMessage, int maxLength, String longMessage) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, blankMessage);
        }
        if (normalized.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return normalized;
    }

    private static List<String> normalizedTags(List<String> tags) {
        return tags.stream()
                .filter(tag -> tag != null)
                .map(String::trim)
                .filter(tag -> !tag.isBlank())
                .distinct()
                .toList();
    }
}
