package com.familyos.task;

import com.familyos.auth.consumer.CurrentSubject;
import com.familyos.auth.consumer.CurrentSubjectResolver;
import com.familyos.family.FamilyRepository;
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
@RequestMapping("/api/v1/tasks")
public class TaskController {
    private final TaskService service;
    private final FamilyRepository families;
    private final CurrentSubjectResolver subjects;

    public TaskController(TaskService service, FamilyRepository families, CurrentSubjectResolver subjects) {
        this.service = service;
        this.families = families;
        this.subjects = subjects;
    }

    @GetMapping
    public List<FamilyTask> list(
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.list(families.single().id(), scope, status, date);
    }

    @GetMapping("/{id}")
    public FamilyTask get(@PathVariable Long id) {
        return service.find(families.single().id(), id);
    }

    @PostMapping
    public FamilyTask create(@RequestBody TaskRequest req) {
        CurrentSubject subject = subjects.current();
        return service.create(subject.familyId(), req, subject.actor());
    }

    @PatchMapping("/{id}")
    public FamilyTask update(@PathVariable Long id, @RequestBody TaskPatchRequest req) {
        return service.update(families.single().id(), id, req);
    }

    @PostMapping("/{id}/complete")
    public FamilyTask complete(@PathVariable Long id, @RequestBody TaskFeedbackRequest req) {
        CurrentSubject subject = subjects.current();
        return service.complete(subject.familyId(), id, req, subject.actor());
    }

    @PostMapping("/{id}/skip")
    public FamilyTask skip(@PathVariable Long id, @RequestBody TaskFeedbackRequest req) {
        CurrentSubject subject = subjects.current();
        return service.skip(subject.familyId(), id, req, subject.actor());
    }

    @PostMapping("/{id}/archive")
    public FamilyTask archive(@PathVariable Long id) {
        return service.archive(families.single().id(), id);
    }
}
