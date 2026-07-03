package com.familyos.task;

import com.familyos.family.FamilyRepository;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/task-drafts")
public class TaskDraftController {
    private final TaskDraftService service;
    private final FamilyRepository families;

    public TaskDraftController(TaskDraftService service, FamilyRepository families) {
        this.service = service;
        this.families = families;
    }

    @PostMapping("/from-suggestion/{suggestionId}")
    public TaskDraft fromSuggestion(@PathVariable Long suggestionId) {
        return service.fromSuggestion(families.single().id(), suggestionId);
    }

    @PostMapping
    public TaskDraft fromInbox(@RequestBody TaskDraftRequest req) {
        return service.fromInbox(families.single().id(), req);
    }
}
