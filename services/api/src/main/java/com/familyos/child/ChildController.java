package com.familyos.child;

import com.familyos.family.FamilyRepository;
import com.familyos.memory.MemoryCandidate;
import com.familyos.task.TaskDraft;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/child")
public class ChildController {
    private final ChildService service;
    private final ChildRegulationService regulationService;
    private final ChildDecisionService decisionService;
    private final FamilyRepository families;

    public ChildController(
            ChildService service,
            ChildRegulationService regulationService,
            ChildDecisionService decisionService,
            FamilyRepository families) {
        this.service = service;
        this.regulationService = regulationService;
        this.decisionService = decisionService;
        this.families = families;
    }

    @GetMapping("/topics")
    public List<ChildGrowthTopic> topics(@RequestParam(defaultValue = "active") String status) {
        return service.listTopics(familyId(), status);
    }

    @PostMapping("/topics")
    public ChildGrowthTopic createTopic(@RequestBody ChildTopicRequest req) {
        return service.createTopic(familyId(), req);
    }

    @GetMapping("/topics/{id}")
    public ChildGrowthTopic topic(@PathVariable Long id) {
        return service.findTopic(familyId(), id);
    }

    @PatchMapping("/topics/{id}")
    public ChildGrowthTopic updateTopic(@PathVariable Long id, @RequestBody ChildTopicRequest req) {
        return service.updateTopic(familyId(), id, req);
    }

    @PostMapping("/topics/{id}/archive")
    public ChildGrowthTopic archiveTopic(@PathVariable Long id) {
        return service.archiveTopic(familyId(), id);
    }

    @GetMapping("/topics/{id}/experiments/current")
    public ChildRuleExperiment currentExperiment(@PathVariable Long id) {
        return service.currentExperiment(familyId(), id);
    }

    @PostMapping("/topics/{id}/experiments")
    public ChildRuleExperiment createExperiment(@PathVariable Long id, @RequestBody ChildRuleExperimentRequest req) {
        return service.createExperiment(familyId(), id, req);
    }

    @PatchMapping("/experiments/{id}")
    public ChildRuleExperiment updateExperiment(@PathVariable Long id, @RequestBody ChildRuleExperimentRequest req) {
        return service.updateExperiment(familyId(), id, req);
    }

    @PostMapping("/experiments/{id}/pause")
    public ChildRuleExperiment pauseExperiment(@PathVariable Long id) {
        return service.pauseExperiment(familyId(), id);
    }

    @PostMapping("/experiments/{id}/complete")
    public ChildRuleExperiment completeExperiment(@PathVariable Long id) {
        return service.completeExperiment(familyId(), id);
    }

    @GetMapping("/topics/{id}/playbooks/current")
    public ChildRulePlaybook currentPlaybook(@PathVariable Long id) {
        return service.currentPlaybook(familyId(), id);
    }

    @PostMapping("/topics/{id}/playbooks")
    public ChildRulePlaybook createPlaybook(@PathVariable Long id, @RequestBody ChildRulePlaybookRequest req) {
        return service.createPlaybook(familyId(), id, req);
    }

    @PatchMapping("/playbooks/{id}")
    public ChildRulePlaybook updatePlaybook(@PathVariable Long id, @RequestBody ChildRulePlaybookRequest req) {
        return service.updatePlaybook(familyId(), id, req);
    }

    @PostMapping("/playbooks/{id}/archive")
    public ChildRulePlaybook archivePlaybook(@PathVariable Long id) {
        return service.archivePlaybook(familyId(), id);
    }

    @PostMapping("/playbooks/{id}/memory-candidates")
    public List<MemoryCandidate> playbookMemoryCandidates(@PathVariable Long id) {
        return service.memoryCandidatesFromPlaybook(familyId(), id);
    }

    @PostMapping("/topics/{id}/playbook-drafts/from-review")
    public ChildRulePlaybookDraft playbookDraft(
            @PathVariable Long id,
            @RequestBody(required = false) ChildRulePlaybookDraftRequest req) {
        return service.draftPlaybookFromReview(familyId(), id, req);
    }

    @PostMapping("/topics/{id}/evening-review-drafts")
    public ChildEveningReviewDraft eveningReviewDraft(
            @PathVariable Long id,
            @RequestBody ChildEveningReviewDraftRequest req) {
        return service.draftEveningReview(familyId(), id, req);
    }

    @PostMapping("/topics/{id}/weekly-review-drafts")
    public ChildWeeklyRuleReviewDraft weeklyReviewDraft(
            @PathVariable Long id,
            @RequestBody(required = false) ChildWeeklyRuleReviewDraftRequest req) {
        return service.draftWeeklyReview(familyId(), id, req);
    }

    @GetMapping("/topics/{id}/weekly-reviews")
    public List<ChildWeeklyRuleReview> weeklyReviews(
            @PathVariable Long id,
            @RequestParam(required = false) Integer limit) {
        return service.listWeeklyReviews(familyId(), id, limit);
    }

    @GetMapping("/topics/{id}/weekly-reviews/{weekStart}")
    public ChildWeeklyRuleReview weeklyReview(
            @PathVariable Long id,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return service.weeklyReview(familyId(), id, weekStart);
    }

    @PostMapping("/topics/{id}/weekly-reviews")
    public ChildWeeklyRuleReview createWeeklyReview(
            @PathVariable Long id,
            @RequestBody ChildWeeklyRuleReviewRequest req) {
        return service.createWeeklyReview(familyId(), id, req);
    }

    @PostMapping("/weekly-reviews/{id}/task-draft")
    public TaskDraft weeklyReviewTaskDraft(@PathVariable Long id) {
        return service.taskDraftFromWeeklyReview(familyId(), id);
    }

    @PostMapping("/weekly-reviews/{id}/memory-candidates")
    public List<MemoryCandidate> weeklyReviewMemoryCandidates(@PathVariable Long id) {
        return service.memoryCandidatesFromWeeklyReview(familyId(), id);
    }

    @GetMapping("/entries")
    public List<ChildGrowthEntry> entries(
            @RequestParam(required = false) Long topicId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return service.listEntries(familyId(), topicId, dateFrom, dateTo);
    }

    @PostMapping("/entries")
    public ChildGrowthEntry createEntry(@RequestBody ChildGrowthEntryRequest req) {
        return service.createEntry(familyId(), req);
    }

    @GetMapping("/entries/{id}")
    public ChildGrowthEntry entry(@PathVariable Long id) {
        return service.findEntry(familyId(), id);
    }

    @PatchMapping("/entries/{id}")
    public ChildGrowthEntry updateEntry(@PathVariable Long id, @RequestBody ChildGrowthEntryRequest req) {
        return service.updateEntry(familyId(), id, req);
    }

    @PostMapping("/entry-drafts/from-text")
    public ChildEntryDraft entryDraftFromText(@RequestBody ChildEntryDraftRequest req) {
        return service.draftEntryFromText(familyId(), req);
    }

    @GetMapping("/topics/{id}/facts")
    public ChildTopicFacts topicFacts(@PathVariable Long id, @RequestParam(required = false) Integer days) {
        return service.topicFacts(familyId(), id, days);
    }

    @PostMapping("/topics/{id}/reviews")
    public ChildRuleReview createReview(@PathVariable Long id) {
        return service.createReview(familyId(), id);
    }

    @GetMapping("/topics/{id}/reviews/latest")
    public ChildRuleReview latestReview(@PathVariable Long id) {
        return service.latestReview(familyId(), id);
    }

    @PostMapping("/reviews/{id}/task-draft")
    public TaskDraft taskDraft(@PathVariable Long id) {
        return service.taskDraftFromReview(familyId(), id);
    }

    @PostMapping("/reviews/{id}/memory-candidates")
    public List<MemoryCandidate> memoryCandidates(@PathVariable Long id) {
        return service.memoryCandidatesFromReview(familyId(), id);
    }

    @GetMapping("/insight")
    public ChildHomeInsight insight() {
        return service.homeInsight(familyId());
    }

    @GetMapping("/regulation/episodes")
    public List<ChildRegulationEpisode> regulationEpisodes(
            @RequestParam(required = false) Long childMemberId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return regulationService.listEpisodes(familyId(), childMemberId, dateFrom, dateTo);
    }

    @PostMapping("/regulation/episodes")
    public ChildRegulationEpisode createRegulationEpisode(@RequestBody ChildRegulationEpisodeRequest req) {
        return regulationService.createEpisode(familyId(), req);
    }

    @PostMapping("/regulation/review-drafts")
    public ChildRegulationReviewDraft regulationReviewDraft(@RequestBody ChildRegulationReviewDraftRequest req) {
        return regulationService.draftReview(familyId(), req);
    }

    @PostMapping("/regulation/reviews")
    public ChildRegulationReview createRegulationReview(@RequestBody ChildRegulationReviewRequest req) {
        return regulationService.createReview(familyId(), req);
    }

    @GetMapping("/regulation/reviews")
    public List<ChildRegulationReview> regulationReviews(
            @RequestParam(required = false) Long childMemberId,
            @RequestParam(required = false) Integer limit) {
        return regulationService.listReviews(familyId(), childMemberId, limit);
    }

    @PostMapping("/regulation/reviews/{id}/task-draft")
    public TaskDraft regulationReviewTaskDraft(@PathVariable Long id) {
        return regulationService.taskDraft(familyId(), id);
    }

    @GetMapping("/decision-context")
    public ChildDecisionContext decisionContext(
            @RequestParam(required = false) Long childMemberId,
            @RequestParam String query) {
        return decisionService.context(familyId(), new ChildDecisionContextRequest(childMemberId, query));
    }

    @PostMapping("/decision-drafts")
    public ChildDecisionDraft decisionDraft(@RequestBody ChildDecisionDraftRequest req) {
        return decisionService.draft(familyId(), req);
    }

    private Long familyId() {
        return families.single().id();
    }
}
