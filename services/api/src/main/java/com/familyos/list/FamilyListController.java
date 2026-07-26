package com.familyos.list;

import com.familyos.family.FamilyRepository;
import java.util.List;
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
@RequestMapping("/api/v1/lists")
public class FamilyListController {
    private final FamilyListService service;
    private final FamilyRepository families;

    public FamilyListController(FamilyListService service, FamilyRepository families) {
        this.service = service;
        this.families = families;
    }

    @GetMapping
    public List<FamilyList> list(@RequestParam(required = false) String status) {
        return service.list(families.single().id(), status);
    }

    @GetMapping("/{id}")
    public FamilyList get(@PathVariable Long id) {
        return service.find(families.single().id(), id);
    }

    @PostMapping
    public FamilyList create(@RequestBody FamilyListRequest request) {
        return service.create(families.single().id(), request);
    }

    @PatchMapping("/{id}")
    public FamilyList update(@PathVariable Long id, @RequestBody FamilyListPatchRequest request) {
        return service.update(families.single().id(), id, request);
    }

    @PostMapping("/{id}/items")
    public FamilyList addItem(@PathVariable Long id, @RequestBody FamilyListItemRequest request) {
        return service.addItem(families.single().id(), id, request);
    }

    @PatchMapping("/{id}/items/{itemId}")
    public FamilyList updateItem(
            @PathVariable Long id,
            @PathVariable Long itemId,
            @RequestBody FamilyListItemPatchRequest request) {
        return service.updateItem(families.single().id(), id, itemId, request);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public FamilyList deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        return service.deleteItem(families.single().id(), id, itemId);
    }

    @PostMapping("/{id}/complete")
    public FamilyList complete(@PathVariable Long id) {
        return service.complete(families.single().id(), id);
    }

    @PostMapping("/{id}/reopen")
    public FamilyList reopen(@PathVariable Long id) {
        return service.reopen(families.single().id(), id);
    }

    @PostMapping("/{id}/archive")
    public FamilyList archive(@PathVariable Long id) {
        return service.archive(families.single().id(), id);
    }
}
