package com.familyos.list;

import com.familyos.family.FamilyRepository;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/list-templates")
public class FamilyListTemplateController {

    private final FamilyListTemplateService service;
    private final FamilyRepository families;

    public FamilyListTemplateController(FamilyListTemplateService service, FamilyRepository families) {
        this.service = service;
        this.families = families;
    }

    @GetMapping
    public List<FamilyListTemplate> list() {
        return service.list(families.single().id());
    }

    @PostMapping
    public FamilyListTemplate create(@Valid @RequestBody FamilyListTemplateRequest request) {
        return service.create(families.single().id(), request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        service.delete(families.single().id(), id);
    }
}
