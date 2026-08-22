package com.familyos.memory;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.familyos.auth.consumer.CurrentSubject;
import com.familyos.auth.consumer.CurrentSubjectResolver;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MemoryController {
    private static final Set<String> CANDIDATE_STATUSES = Set.of("pending", "confirmed", "rejected");

    private final CandidateRepository candidates;
    private final MemoryRepository memories;
    private final MemoryService service;
    private final FamilyRepository families;
    private final CurrentSubjectResolver subjects;

    public record ConfirmCandidateRequest(@JsonAlias("confirm_sensitive") Boolean confirmSensitive) {}

    public MemoryController(
            CandidateRepository candidates,
            MemoryRepository memories,
            MemoryService service,
            FamilyRepository families,
            CurrentSubjectResolver subjects) {
        this.candidates = candidates;
        this.memories = memories;
        this.service = service;
        this.families = families;
        this.subjects = subjects;
    }

    @GetMapping("/memory-candidates")
    public List<MemoryCandidate> candidates(@RequestParam(defaultValue = "pending") String status) {
        return candidates.findByFamilyIdAndStatus(families.single().id(), validateCandidateStatus(status));
    }

    @PatchMapping("/memory-candidates/{id}")
    public MemoryCandidate patch(@PathVariable Long id, @RequestBody CandidatePatchRequest req) {
        CurrentSubject subject = subjects.current();
        return service.patch(id, req, subject.actor());
    }

    @PostMapping("/memory-candidates/{id}/confirm")
    public FamilyMemory confirm(@PathVariable Long id, @RequestBody(required = false) ConfirmCandidateRequest req) {
        CurrentSubject subject = subjects.current();
        return service.confirm(id, req != null && Boolean.TRUE.equals(req.confirmSensitive()), subject.actor());
    }

    @GetMapping("/memories")
    public Map<String, Long> count() {
        return Map.of("count", memories.countByFamilyId(families.single().id()));
    }

    @GetMapping("/memories/recent")
    public List<FamilyMemory> recentMemories(@RequestParam(defaultValue = "20") int limit) {
        int boundedLimit = Math.max(1, Math.min(limit, 100));
        return memories.findByFamilyIdOrderByOccurredDateDesc(families.single().id()).stream()
                .limit(boundedLimit)
                .toList();
    }

    @PatchMapping("/memories/{id}")
    public FamilyMemory updateMemory(@PathVariable Long id, @RequestBody MemoryUpdateRequest req) {
        return service.updateMemory(id, req);
    }

    @DeleteMapping("/memories/{id}")
    public void deleteMemory(@PathVariable Long id) {
        service.deleteMemory(id);
    }

    private static String validateCandidateStatus(String status) {
        String normalized = status == null ? "" : status.trim();
        if (!CANDIDATE_STATUSES.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "候选状态无效");
        }
        return normalized;
    }
}
