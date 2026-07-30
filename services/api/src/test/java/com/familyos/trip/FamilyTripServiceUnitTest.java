package com.familyos.trip;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.list.FamilyList;
import com.familyos.list.FamilyListItemRequest;
import com.familyos.list.FamilyListRequest;
import com.familyos.list.FamilyListService;
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FamilyTripServiceUnitTest {

    @Test
    void createsNormalizedTripAndDeduplicatesMembers() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyTripService service = service(trips);
        when(trips.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyTrip result = service.create(1L, new FamilyTripRequest(
                "  成都亲子旅行  ",
                "  成都  ",
                LocalDate.parse("2026-08-10"),
                LocalDate.parse("2026-08-14"),
                "  慢一点走  ",
                "private",
                List.of(2L, 1L, 2L)));

        assertThat(result.title()).isEqualTo("成都亲子旅行");
        assertThat(result.destination()).isEqualTo("成都");
        assertThat(result.notes()).isEqualTo("慢一点走");
        assertThat(result.status()).isEqualTo("active");
        assertThat(result.memberIds()).containsExactly(2L, 1L);
    }

    @Test
    void rejectsInvalidDatesAndMembersOutsideFamily() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyTripService service = service(trips);

        assertThatThrownBy(() -> service.create(1L, new FamilyTripRequest(
                "旅行",
                "成都",
                LocalDate.parse("2026-08-14"),
                LocalDate.parse("2026-08-10"),
                null,
                "normal",
                List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessage("旅行结束日期不能早于开始日期");

        assertThatThrownBy(() -> service.create(1L, new FamilyTripRequest(
                "旅行",
                "成都",
                LocalDate.parse("2026-08-10"),
                LocalDate.parse("2026-08-14"),
                null,
                "normal",
                List.of(99L))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("同行成员不属于当前家庭");

        verify(trips, never()).insert(any());
    }

    @Test
    void rejectsTripLongerThanNinetyCalendarDays() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);

        assertThatThrownBy(() -> service(trips).create(1L, new FamilyTripRequest(
                "跨季旅行",
                "多地",
                LocalDate.parse("2026-08-01"),
                LocalDate.parse("2026-10-30"),
                null,
                "normal",
                List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessage("单次旅行最长 90 天");

        verify(trips, never()).insert(any());
    }

    @Test
    void addsItineraryWithinTripAndKeepsRepositoryOrderingPosition() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyTrip active = trip("active", List.of());
        FamilyTrip withItem = trip("active", List.of(itinerary()));
        when(trips.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(active), Optional.of(withItem));
        when(trips.itineraryCount(10L)).thenReturn(1);
        when(trips.nextItineraryPosition(10L)).thenReturn(1);
        when(trips.insertItineraryItem(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<FamilyTripItineraryItem> captor =
                ArgumentCaptor.forClass(FamilyTripItineraryItem.class);

        FamilyTrip result = service(trips).addItineraryItem(
                1L,
                10L,
                new FamilyTripItineraryItemRequest(
                        LocalDate.parse("2026-08-11"),
                        LocalTime.parse("10:00"),
                        LocalTime.parse("12:00"),
                        "  熊猫基地  ",
                        "  成都大熊猫繁育基地  ",
                        null));

        verify(trips).insertItineraryItem(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("熊猫基地");
        assertThat(captor.getValue().position()).isEqualTo(1);
        assertThat(result.itineraryItems()).hasSize(1);
    }

    @Test
    void rejectsItineraryOutsideTripAndInvalidTime() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        when(trips.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(trip("active", List.of())));
        when(trips.itineraryCount(10L)).thenReturn(0);
        when(trips.nextItineraryPosition(10L)).thenReturn(0);
        FamilyTripService service = service(trips);

        assertThatThrownBy(() -> service.addItineraryItem(
                1L,
                10L,
                new FamilyTripItineraryItemRequest(
                        LocalDate.parse("2026-08-20"),
                        null,
                        null,
                        "返程",
                        null,
                        null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("行程日期必须在旅行日期范围内");

        assertThatThrownBy(() -> service.addItineraryItem(
                1L,
                10L,
                new FamilyTripItineraryItemRequest(
                        LocalDate.parse("2026-08-11"),
                        LocalTime.parse("12:00"),
                        LocalTime.parse("10:00"),
                        "午餐",
                        null,
                        null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("行程结束时间必须晚于开始时间");
    }

    @Test
    void rejectsItineraryAfterTripLimit() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        when(trips.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(trip("active", List.of())));
        when(trips.itineraryCount(10L)).thenReturn(200);

        assertThatThrownBy(() -> service(trips).addItineraryItem(
                1L,
                10L,
                new FamilyTripItineraryItemRequest(
                        LocalDate.parse("2026-08-11"),
                        null,
                        null,
                        "超额行程",
                        null,
                        null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("每趟旅行最多 200 条行程");

        verify(trips, never()).insertItineraryItem(any());
    }

    @Test
    void rejectsDateUpdateThatWouldExcludeItinerary() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        when(trips.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(trip("active", List.of(itinerary()))));
        when(trips.hasItineraryOutsideRange(
                        10L,
                        LocalDate.parse("2026-08-12"),
                        LocalDate.parse("2026-08-14")))
                .thenReturn(true);

        assertThatThrownBy(() -> service(trips).update(
                1L,
                10L,
                new FamilyTripPatchRequest(
                        "成都旅行",
                        "成都",
                        LocalDate.parse("2026-08-12"),
                        LocalDate.parse("2026-08-14"),
                        null,
                        "normal",
                        List.of(1L))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("新的旅行日期范围不能排除已有行程");

        verify(trips, never()).update(any());
    }

    @Test
    void completedTripRequiresReopenAndArchiveIsTerminal() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyTrip completed = trip("completed", List.of());
        FamilyTrip active = trip("active", List.of());
        FamilyTrip archived = trip("archived", List.of());
        when(trips.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(completed), Optional.of(completed), Optional.of(archived));
        when(trips.update(any())).thenReturn(active);
        FamilyTripService service = service(trips);

        assertThatThrownBy(() -> service.addItineraryItem(
                1L,
                10L,
                new FamilyTripItineraryItemRequest(
                        LocalDate.parse("2026-08-11"),
                        null,
                        null,
                        "新增行程",
                        null,
                        null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("已完成旅行请先重新打开");

        assertThat(service.reopen(1L, 10L).status()).isEqualTo("active");

        assertThatThrownBy(() -> service.reopen(1L, 10L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("已归档旅行不能重新打开");
    }

    @Test
    void createsManualPreparationListAndLinksItAtomically() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyListService lists = mock(FamilyListService.class);
        FamilyTrip active = trip("active", List.of());
        FamilyTrip linked = withPreparation(active, preparationList());
        FamilyListRequest request = preparationListRequest();
        FamilyList created = familyList("active");
        when(trips.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(active), Optional.of(linked));
        when(lists.create(1L, request)).thenReturn(created);
        when(trips.findTripIdByPreparationListId(30L)).thenReturn(Optional.empty());

        FamilyTrip result = service(trips, lists).createPreparationList(1L, 10L, request);

        verify(lists).create(1L, request);
        verify(trips).linkPreparationList(10L, 30L);
        assertThat(result.preparationLists()).containsExactly(preparationList());
    }

    @Test
    void preparationListLinkIsIdempotentButRejectsAnotherTripOwner() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyListService lists = mock(FamilyListService.class);
        FamilyTrip active = trip("active", List.of());
        FamilyList existing = familyList("active");
        when(trips.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(active), Optional.of(active), Optional.of(active));
        when(lists.find(1L, 30L)).thenReturn(existing);
        when(trips.findTripIdByPreparationListId(30L))
                .thenReturn(Optional.of(10L), Optional.of(99L));

        assertThat(service(trips, lists).linkPreparationList(1L, 10L, 30L))
                .isEqualTo(active);
        assertThatThrownBy(() -> service(trips, lists).linkPreparationList(1L, 10L, 30L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("这张清单已关联其他旅行");

        verify(trips).linkPreparationList(10L, 30L);
    }

    @Test
    void rejectsArchivedListAndCompletedTripAssociationWrites() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyListService lists = mock(FamilyListService.class);
        when(trips.findByIdAndFamilyId(10L, 1L))
                .thenReturn(
                        Optional.of(trip("active", List.of())),
                        Optional.of(trip("completed", List.of())));
        when(lists.find(1L, 30L)).thenReturn(familyList("archived"));

        assertThatThrownBy(() -> service(trips, lists).linkPreparationList(1L, 10L, 30L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("已归档清单不能关联旅行");
        assertThatThrownBy(() -> service(trips, lists).linkPreparationList(1L, 10L, 30L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("已完成旅行请先重新打开");

        verify(trips, never()).linkPreparationList(any(), any());
    }

    @Test
    void unlinkKeepsListAndReturnsUpdatedTrip() {
        FamilyTripRepository trips = mock(FamilyTripRepository.class);
        FamilyListService lists = mock(FamilyListService.class);
        FamilyTrip active = trip("active", List.of());
        when(trips.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(active), Optional.of(active));
        when(lists.find(1L, 30L)).thenReturn(familyList("completed"));

        assertThat(service(trips, lists).unlinkPreparationList(1L, 10L, 30L))
                .isEqualTo(active);

        verify(lists).find(1L, 30L);
        verify(trips).unlinkPreparationList(10L, 30L);
    }

    private static FamilyTripService service(FamilyTripRepository trips) {
        return service(trips, mock(FamilyListService.class));
    }

    private static FamilyTripService service(FamilyTripRepository trips, FamilyListService lists) {
        return new FamilyTripService(
                trips,
                lists,
                familyRepository(),
                memberRepository(),
                fixedClock());
    }

    private static FamilyRepository familyRepository() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.findById(1L)).thenReturn(Optional.of(new Family(
                1L,
                "我的家庭",
                "Asia/Shanghai",
                Instant.EPOCH,
                Instant.EPOCH)));
        return families;
    }

    private static MemberRepository memberRepository() {
        MemberRepository members = mock(MemberRepository.class);
        when(members.findByFamilyId(1L)).thenReturn(List.of(
                member(1L, "爸爸"),
                member(2L, "孩子")));
        return members;
    }

    private static Member member(Long id, String displayName) {
        return new Member(
                id,
                1L,
                displayName,
                "other",
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }

    private static FamilyTrip trip(String status, List<FamilyTripItineraryItem> itinerary) {
        Instant now = Instant.parse("2026-07-30T00:00:00Z");
        return new FamilyTrip(
                10L,
                1L,
                "成都旅行",
                "成都",
                LocalDate.parse("2026-08-10"),
                LocalDate.parse("2026-08-14"),
                status,
                null,
                "normal",
                "completed".equals(status) ? now : null,
                now,
                now,
                List.of(1L, 2L),
                itinerary,
                List.of());
    }

    private static FamilyTrip withPreparation(
            FamilyTrip trip,
            FamilyTripPreparationList preparationList) {
        return new FamilyTrip(
                trip.id(),
                trip.familyId(),
                trip.title(),
                trip.destination(),
                trip.startDate(),
                trip.endDate(),
                trip.status(),
                trip.notes(),
                trip.sensitivityLevel(),
                trip.completedAt(),
                trip.createdAt(),
                trip.updatedAt(),
                trip.memberIds(),
                trip.itineraryItems(),
                List.of(preparationList));
    }

    private static FamilyTripPreparationList preparationList() {
        return new FamilyTripPreparationList(
                30L,
                "成都旅行准备",
                "packing",
                LocalDate.parse("2026-08-10"),
                "active",
                "normal",
                0,
                1);
    }

    private static FamilyListRequest preparationListRequest() {
        return new FamilyListRequest(
                "成都旅行准备",
                "packing",
                LocalDate.parse("2026-08-10"),
                "manual",
                null,
                "normal",
                List.of(new FamilyListItemRequest("身份证", null, null)));
    }

    private static FamilyList familyList(String status) {
        Instant now = Instant.parse("2026-07-30T00:00:00Z");
        return new FamilyList(
                30L,
                1L,
                "成都旅行准备",
                "packing",
                LocalDate.parse("2026-08-10"),
                status,
                "manual",
                null,
                "normal",
                "completed".equals(status) ? now : null,
                now,
                now,
                List.of());
    }

    private static FamilyTripItineraryItem itinerary() {
        Instant now = Instant.parse("2026-07-30T00:00:00Z");
        return new FamilyTripItineraryItem(
                20L,
                10L,
                LocalDate.parse("2026-08-11"),
                LocalTime.parse("10:00"),
                null,
                0,
                "熊猫基地",
                null,
                null,
                now,
                now);
    }

    private static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-07-30T00:30:00Z"), ZoneOffset.UTC);
    }
}
