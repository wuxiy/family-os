package com.familyos.copilot;

import com.familyos.family.FamilyRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/action-drafts")
public class ActionDraftController {
    private final ActionDraftService service;
    private final FamilyRepository families;

    public ActionDraftController(ActionDraftService service, FamilyRepository families) {
        this.service = service;
        this.families = families;
    }

    @PostMapping
    public ActionDraft create(@RequestBody ActionDraftRequest request) {
        return service.create(families.single().id(), request);
    }
}
