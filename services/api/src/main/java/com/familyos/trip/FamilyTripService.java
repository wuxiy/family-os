package com.familyos.trip;

import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.list.FamilyList;
import com.familyos.list.FamilyListRequest;
import com.familyos.list.FamilyListService;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FamilyTripService {
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int DESTINATION_MAX_LENGTH = 200;
    private static final int TRIP_NOTES_MAX_LENGTH = 4000;
    private static final int ITEM_TITLE_MAX_LENGTH = 160;
    private static final int LOCATION_MAX_LENGTH = 240;
    private static final int ITEM_NOTES_MAX_LENGTH = 2000;
    private static final int ITINERARY_LIMIT = 200;
    private static final int TRIP_MAX_DAYS = 90;
    private static final Set<String> STATUSES = Set.of("active", "completed", "archived");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");

    private final FamilyTripRepository trips;
    private final FamilyListService familyLists;
    private final FamilyRepository families;
    private final MemberRepository members;
    private final Clock clock;

    public FamilyTripService(
            FamilyTripRepository trips,
            FamilyListService familyLists,
            FamilyRepository families,
            MemberRepository members,
            Clock clock) {
        this.trips = trips;
        this.familyLists = familyLists;
        this.families = families;
        this.members = members;
        this.clock = clock;
    }

    public List<FamilyTrip> list(Long familyId, String status) {
        requireFamily(familyId);
        return trips.findByFamilyIdAndStatus(
                familyId,
                normalizeEnum(status, STATUSES, "active", "旅行状态无效"));
    }

    public FamilyTrip find(Long familyId, Long id) {
        requireFamily(familyId);
        return requireTrip(familyId, id);
    }

    @Transactional
    public FamilyTrip create(Long familyId, FamilyTripRequest request) {
        requireFamily(familyId);
        if (request == null) {
            throw validation("旅行内容不能为空");
        }
        LocalDate startDate = requiredDate(request.startDate(), "旅行开始日期不能为空");
        LocalDate endDate = requiredDate(request.endDate(), "旅行结束日期不能为空");
        validateDateRange(startDate, endDate);
        Instant now = Instant.now(clock);
        FamilyTrip trip = new FamilyTrip(
                null,
                familyId,
                requiredText(request.title(), "旅行标题不能为空", TITLE_MAX_LENGTH, "旅行标题最多 120 字"),
                requiredText(
                        request.destination(),
                        "旅行目的地不能为空",
                        DESTINATION_MAX_LENGTH,
                        "旅行目的地最多 200 字"),
                startDate,
                endDate,
                "active",
                optionalText(request.notes(), TRIP_NOTES_MAX_LENGTH, "旅行备注最多 4000 字"),
                normalizeEnum(request.sensitivityLevel(), SENSITIVITIES, "normal", "敏感等级无效"),
                null,
                now,
                now,
                validateMemberIds(familyId, request.memberIds()),
                List.of(),
                List.of());
        return trips.insert(trip);
    }

    @Transactional
    public FamilyTrip update(Long familyId, Long id, FamilyTripPatchRequest request) {
        if (request == null) {
            throw validation("旅行内容不能为空");
        }
        FamilyTrip existing = requireMutableTrip(familyId, id);
        LocalDate startDate = request.startDate() == null ? existing.startDate() : request.startDate();
        LocalDate endDate = request.endDate() == null ? existing.endDate() : request.endDate();
        validateDateRange(startDate, endDate);
        if (trips.hasItineraryOutsideRange(id, startDate, endDate)) {
            throw validation("新的旅行日期范围不能排除已有行程");
        }
        FamilyTrip updated = new FamilyTrip(
                existing.id(),
                existing.familyId(),
                request.title() == null
                        ? existing.title()
                        : requiredText(request.title(), "旅行标题不能为空", TITLE_MAX_LENGTH, "旅行标题最多 120 字"),
                request.destination() == null
                        ? existing.destination()
                        : requiredText(
                                request.destination(),
                                "旅行目的地不能为空",
                                DESTINATION_MAX_LENGTH,
                                "旅行目的地最多 200 字"),
                startDate,
                endDate,
                existing.status(),
                optionalText(request.notes(), TRIP_NOTES_MAX_LENGTH, "旅行备注最多 4000 字"),
                normalizeEnum(
                        request.sensitivityLevel(),
                        SENSITIVITIES,
                        existing.sensitivityLevel(),
                        "敏感等级无效"),
                existing.completedAt(),
                existing.createdAt(),
                Instant.now(clock),
                request.memberIds() == null
                        ? existing.memberIds()
                        : validateMemberIds(familyId, request.memberIds()),
                existing.itineraryItems(),
                existing.preparationLists());
        return trips.update(updated);
    }

    @Transactional
    public FamilyTrip addItineraryItem(
            Long familyId,
            Long tripId,
            FamilyTripItineraryItemRequest request) {
        FamilyTrip trip = requireMutableTrip(familyId, tripId);
        if (request == null) {
            throw validation("行程内容不能为空");
        }
        if (trips.itineraryCount(tripId) >= ITINERARY_LIMIT) {
            throw validation("每趟旅行最多 200 条行程");
        }
        Instant now = Instant.now(clock);
        FamilyTripItineraryItem item = normalizeItinerary(
                null,
                trip,
                request.itemDate(),
                request.startTime(),
                request.endTime(),
                trips.nextItineraryPosition(tripId),
                request.title(),
                request.location(),
                request.notes(),
                now,
                now);
        trips.insertItineraryItem(item);
        return requireTrip(familyId, tripId);
    }

    @Transactional
    public FamilyTrip updateItineraryItem(
            Long familyId,
            Long tripId,
            Long itemId,
            FamilyTripItineraryItemPatchRequest request) {
        FamilyTrip trip = requireMutableTrip(familyId, tripId);
        if (request == null) {
            throw validation("行程内容不能为空");
        }
        FamilyTripItineraryItem existing = trips.findItineraryItem(itemId, tripId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        FamilyTripItineraryItem updated = normalizeItinerary(
                existing.id(),
                trip,
                request.itemDate() == null ? existing.itemDate() : request.itemDate(),
                request.startTime(),
                request.endTime(),
                existing.position(),
                request.title() == null ? existing.title() : request.title(),
                request.location(),
                request.notes(),
                existing.createdAt(),
                Instant.now(clock));
        trips.updateItineraryItem(updated);
        return requireTrip(familyId, tripId);
    }

    @Transactional
    public FamilyTrip deleteItineraryItem(Long familyId, Long tripId, Long itemId) {
        requireMutableTrip(familyId, tripId);
        trips.findItineraryItem(itemId, tripId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        trips.deleteItineraryItem(itemId, tripId);
        return requireTrip(familyId, tripId);
    }

    @Transactional
    public FamilyTrip createPreparationList(
            Long familyId,
            Long tripId,
            FamilyListRequest request) {
        requireMutableTrip(familyId, tripId);
        if (request == null) {
            throw validation("准备清单内容不能为空");
        }
        if (request.sourceDraftKey() != null
                || (request.sourceType() != null
                        && !request.sourceType().isBlank()
                        && !"manual".equals(request.sourceType().trim()))) {
            throw validation("旅行内只能手动新建准备清单");
        }
        FamilyList created = familyLists.create(familyId, request);
        attachPreparationList(tripId, created);
        return requireTrip(familyId, tripId);
    }

    @Transactional
    public FamilyTrip linkPreparationList(Long familyId, Long tripId, Long listId) {
        requireMutableTrip(familyId, tripId);
        FamilyList list = familyLists.find(familyId, listId);
        attachPreparationList(tripId, list);
        return requireTrip(familyId, tripId);
    }

    @Transactional
    public FamilyTrip unlinkPreparationList(Long familyId, Long tripId, Long listId) {
        requireMutableTrip(familyId, tripId);
        familyLists.find(familyId, listId);
        trips.unlinkPreparationList(tripId, listId);
        return requireTrip(familyId, tripId);
    }

    @Transactional
    public FamilyTrip complete(Long familyId, Long id) {
        FamilyTrip existing = requireTrip(familyId, id);
        if ("archived".equals(existing.status())) {
            throw validation("已归档旅行不能标记完成");
        }
        if ("completed".equals(existing.status())) {
            return existing;
        }
        Instant now = Instant.now(clock);
        return trips.update(withStatus(existing, "completed", now, now));
    }

    @Transactional
    public FamilyTrip reopen(Long familyId, Long id) {
        FamilyTrip existing = requireTrip(familyId, id);
        if ("archived".equals(existing.status())) {
            throw validation("已归档旅行不能重新打开");
        }
        if ("active".equals(existing.status())) {
            return existing;
        }
        return trips.update(withStatus(existing, "active", null, Instant.now(clock)));
    }

    @Transactional
    public FamilyTrip archive(Long familyId, Long id) {
        FamilyTrip existing = requireTrip(familyId, id);
        if ("archived".equals(existing.status())) {
            return existing;
        }
        return trips.update(withStatus(existing, "archived", existing.completedAt(), Instant.now(clock)));
    }

    private FamilyTripItineraryItem normalizeItinerary(
            Long id,
            FamilyTrip trip,
            LocalDate itemDate,
            LocalTime startTime,
            LocalTime endTime,
            int position,
            String title,
            String location,
            String notes,
            Instant createdAt,
            Instant updatedAt) {
        LocalDate normalizedDate = requiredDate(itemDate, "行程日期不能为空");
        if (normalizedDate.isBefore(trip.startDate()) || normalizedDate.isAfter(trip.endDate())) {
            throw validation("行程日期必须在旅行日期范围内");
        }
        if (startTime == null && endTime != null) {
            throw validation("填写结束时间前需要先填写开始时间");
        }
        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            throw validation("行程结束时间必须晚于开始时间");
        }
        return new FamilyTripItineraryItem(
                id,
                trip.id(),
                normalizedDate,
                startTime,
                endTime,
                position,
                requiredText(title, "行程标题不能为空", ITEM_TITLE_MAX_LENGTH, "行程标题最多 160 字"),
                optionalText(location, LOCATION_MAX_LENGTH, "行程地点最多 240 字"),
                optionalText(notes, ITEM_NOTES_MAX_LENGTH, "行程备注最多 2000 字"),
                createdAt,
                updatedAt);
    }

    private FamilyTrip requireMutableTrip(Long familyId, Long id) {
        FamilyTrip trip = requireTrip(familyId, id);
        if ("archived".equals(trip.status())) {
            throw validation("已归档旅行不能修改");
        }
        if ("completed".equals(trip.status())) {
            throw validation("已完成旅行请先重新打开");
        }
        return trip;
    }

    private void attachPreparationList(Long tripId, FamilyList list) {
        if ("archived".equals(list.status())) {
            throw validation("已归档清单不能关联旅行");
        }
        Long linkedTripId = trips.findTripIdByPreparationListId(list.id()).orElse(null);
        if (linkedTripId != null && !linkedTripId.equals(tripId)) {
            throw validation("这张清单已关联其他旅行");
        }
        trips.linkPreparationList(tripId, list.id());
    }

    private FamilyTrip requireTrip(Long familyId, Long id) {
        requireFamily(familyId);
        return trips.findByIdAndFamilyId(id, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "旅行不存在"));
    }

    private void requireFamily(Long familyId) {
        families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
    }

    private List<Long> validateMemberIds(Long familyId, List<Long> requestedIds) {
        if (requestedIds == null || requestedIds.isEmpty()) {
            return List.of();
        }
        if (requestedIds.stream().anyMatch(java.util.Objects::isNull)) {
            throw validation("同行成员无效");
        }
        LinkedHashSet<Long> normalized = new LinkedHashSet<>(requestedIds);
        Set<Long> familyMemberIds = members.findByFamilyId(familyId).stream()
                .map(Member::id)
                .collect(java.util.stream.Collectors.toSet());
        if (!familyMemberIds.containsAll(normalized)) {
            throw validation("同行成员不属于当前家庭");
        }
        return List.copyOf(normalized);
    }

    private static void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw validation("旅行结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) >= TRIP_MAX_DAYS) {
            throw validation("单次旅行最长 90 天");
        }
    }

    private static LocalDate requiredDate(LocalDate value, String message) {
        if (value == null) {
            throw validation(message);
        }
        return value;
    }

    private static String requiredText(
            String value,
            String blankMessage,
            int maxLength,
            String longMessage) {
        if (value == null || value.isBlank()) {
            throw validation(blankMessage);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw validation(longMessage);
        }
        return trimmed;
    }

    private static String optionalText(String value, int maxLength, String longMessage) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw validation(longMessage);
        }
        return trimmed;
    }

    private static String normalizeEnum(
            String value,
            Set<String> allowed,
            String fallback,
            String message) {
        String normalized = value == null || value.isBlank() ? fallback : value.trim();
        if (!allowed.contains(normalized)) {
            throw validation(message);
        }
        return normalized;
    }

    private static FamilyTrip withStatus(
            FamilyTrip trip,
            String status,
            Instant completedAt,
            Instant updatedAt) {
        return new FamilyTrip(
                trip.id(),
                trip.familyId(),
                trip.title(),
                trip.destination(),
                trip.startDate(),
                trip.endDate(),
                status,
                trip.notes(),
                trip.sensitivityLevel(),
                completedAt,
                trip.createdAt(),
                updatedAt,
                trip.memberIds(),
                trip.itineraryItems(),
                trip.preparationLists());
    }

    private static BusinessException validation(String message) {
        return new BusinessException(ErrorCode.VALIDATION_ERROR, message);
    }
}
