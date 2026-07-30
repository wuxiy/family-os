package com.familyos.trip;

import com.familyos.family.FamilyRepository;
import com.familyos.list.FamilyListRequest;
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
@RequestMapping("/api/v1/trips")
public class FamilyTripController {
    private final FamilyTripService trips;
    private final FamilyRepository families;

    public FamilyTripController(FamilyTripService trips, FamilyRepository families) {
        this.trips = trips;
        this.families = families;
    }

    @GetMapping
    public List<FamilyTrip> list(@RequestParam(required = false) String status) {
        return trips.list(families.single().id(), status);
    }

    @GetMapping("/{id}")
    public FamilyTrip get(@PathVariable Long id) {
        return trips.find(families.single().id(), id);
    }

    @PostMapping
    public FamilyTrip create(@RequestBody FamilyTripRequest request) {
        return trips.create(families.single().id(), request);
    }

    @PatchMapping("/{id}")
    public FamilyTrip update(@PathVariable Long id, @RequestBody FamilyTripPatchRequest request) {
        return trips.update(families.single().id(), id, request);
    }

    @PostMapping("/{id}/complete")
    public FamilyTrip complete(@PathVariable Long id) {
        return trips.complete(families.single().id(), id);
    }

    @PostMapping("/{id}/reopen")
    public FamilyTrip reopen(@PathVariable Long id) {
        return trips.reopen(families.single().id(), id);
    }

    @PostMapping("/{id}/archive")
    public FamilyTrip archive(@PathVariable Long id) {
        return trips.archive(families.single().id(), id);
    }

    @PostMapping("/{id}/itinerary-items")
    public FamilyTrip addItineraryItem(
            @PathVariable Long id,
            @RequestBody FamilyTripItineraryItemRequest request) {
        return trips.addItineraryItem(families.single().id(), id, request);
    }

    @PatchMapping("/{id}/itinerary-items/{itemId}")
    public FamilyTrip updateItineraryItem(
            @PathVariable Long id,
            @PathVariable Long itemId,
            @RequestBody FamilyTripItineraryItemPatchRequest request) {
        return trips.updateItineraryItem(families.single().id(), id, itemId, request);
    }

    @DeleteMapping("/{id}/itinerary-items/{itemId}")
    public FamilyTrip deleteItineraryItem(@PathVariable Long id, @PathVariable Long itemId) {
        return trips.deleteItineraryItem(families.single().id(), id, itemId);
    }

    @PostMapping("/{id}/preparation-lists")
    public FamilyTrip createPreparationList(
            @PathVariable Long id,
            @RequestBody FamilyListRequest request) {
        return trips.createPreparationList(families.single().id(), id, request);
    }

    @PostMapping("/{id}/preparation-lists/{listId}")
    public FamilyTrip linkPreparationList(@PathVariable Long id, @PathVariable Long listId) {
        return trips.linkPreparationList(families.single().id(), id, listId);
    }

    @DeleteMapping("/{id}/preparation-lists/{listId}")
    public FamilyTrip unlinkPreparationList(@PathVariable Long id, @PathVariable Long listId) {
        return trips.unlinkPreparationList(families.single().id(), id, listId);
    }
}
