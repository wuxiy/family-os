package com.familyos.list;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FamilyListServiceUnitTest {

    @Test
    void createsNormalizedAiListWithItemsInOneRepositoryCall() {
        FamilyListRepository lists = mock(FamilyListRepository.class);
        FamilyListService service = service(lists);
        UUID draftKey = UUID.fromString("4fae9b94-89de-4fe4-9467-07b5b0cc32be");
        when(lists.findByFamilyIdAndSourceDraftKey(1L, draftKey)).thenReturn(Optional.empty());
        when(lists.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyList result = service.create(1L, new FamilyListRequest(
                "  体检材料准备  ",
                "medical",
                LocalDate.parse("2026-07-26"),
                "ai_inbox",
                draftKey,
                "private",
                List.of(
                        new FamilyListItemRequest("  医保卡  ", null, null),
                        new FamilyListItemRequest("检查单", " 1 份 ", null))));

        assertThat(result.title()).isEqualTo("体检材料准备");
        assertThat(result.status()).isEqualTo("active");
        assertThat(result.sourceDraftKey()).isEqualTo(draftKey);
        assertThat(result.items()).extracting(FamilyListItem::content).containsExactly("医保卡", "检查单");
        assertThat(result.items().get(1).quantity()).isEqualTo("1 份");
        assertThat(result.items()).extracting(FamilyListItem::position).containsExactly(0, 1);
    }

    @Test
    void repeatedDraftConfirmationReturnsExistingList() {
        FamilyListRepository lists = mock(FamilyListRepository.class);
        FamilyListService service = service(lists);
        UUID draftKey = UUID.fromString("4fae9b94-89de-4fe4-9467-07b5b0cc32be");
        FamilyList existing = familyList("active", false);
        when(lists.findByFamilyIdAndSourceDraftKey(1L, draftKey)).thenReturn(Optional.of(existing));

        FamilyList result = service.create(1L, new FamilyListRequest(
                "重复确认",
                "other",
                null,
                "ai_inbox",
                draftKey,
                "normal",
                List.of(new FamilyListItemRequest("一项", null, null))));

        assertThat(result).isSameAs(existing);
        verify(lists, never()).insert(any());
    }

    @Test
    void checkingLastItemCompletesList() {
        FamilyListRepository lists = mock(FamilyListRepository.class);
        FamilyListService service = service(lists);
        FamilyList active = familyList("active", false);
        FamilyList completed = familyList("completed", true);
        FamilyListItem item = active.items().getFirst();
        when(lists.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(active), Optional.of(completed));
        when(lists.findItemByIdAndListId(20L, 10L)).thenReturn(Optional.of(item));
        when(lists.updateItem(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(lists.allChecked(10L)).thenReturn(true);
        when(lists.update(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<FamilyList> listCaptor = ArgumentCaptor.forClass(FamilyList.class);

        FamilyList result = service.updateItem(
                1L,
                10L,
                20L,
                new FamilyListItemPatchRequest(null, null, null, null, true));

        verify(lists).update(listCaptor.capture());
        assertThat(listCaptor.getValue().status()).isEqualTo("completed");
        assertThat(listCaptor.getValue().completedAt()).isNotNull();
        assertThat(result.status()).isEqualTo("completed");
    }

    @Test
    void uncheckingCompletedItemReopensList() {
        FamilyListRepository lists = mock(FamilyListRepository.class);
        FamilyListService service = service(lists);
        FamilyList completed = familyList("completed", true);
        FamilyList active = familyList("active", false);
        FamilyListItem item = completed.items().getFirst();
        when(lists.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(completed), Optional.of(active));
        when(lists.findItemByIdAndListId(20L, 10L)).thenReturn(Optional.of(item));
        when(lists.updateItem(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(lists.update(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<FamilyList> listCaptor = ArgumentCaptor.forClass(FamilyList.class);

        FamilyList result = service.updateItem(
                1L,
                10L,
                20L,
                new FamilyListItemPatchRequest(null, null, null, null, false));

        verify(lists).update(listCaptor.capture());
        assertThat(listCaptor.getValue().status()).isEqualTo("active");
        assertThat(listCaptor.getValue().completedAt()).isNull();
        assertThat(result.status()).isEqualTo("active");
    }

    @Test
    void rejectsDeletingLastItemAndManualDraftKey() {
        FamilyListRepository lists = mock(FamilyListRepository.class);
        FamilyListService service = service(lists);
        FamilyList active = familyList("active", false);
        when(lists.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(active));
        when(lists.findItemByIdAndListId(20L, 10L)).thenReturn(Optional.of(active.items().getFirst()));
        when(lists.itemCount(10L)).thenReturn(1);

        assertThatThrownBy(() -> service.deleteItem(1L, 10L, 20L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("清单至少保留一项");
        assertThatThrownBy(() -> service.create(1L, new FamilyListRequest(
                "手动清单",
                "other",
                null,
                "manual",
                UUID.randomUUID(),
                "normal",
                List.of(new FamilyListItemRequest("一项", null, null)))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("手动清单不能带 AI 草稿标识");
        verify(lists, never()).deleteItem(20L, 10L);
    }

    private static FamilyListService service(FamilyListRepository lists) {
        return new FamilyListService(lists, familyRepository(), fixedClock());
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

    private static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-07-25T00:30:00Z"), ZoneOffset.UTC);
    }

    private static FamilyList familyList(String status, boolean checked) {
        Instant now = Instant.parse("2026-07-25T00:00:00Z");
        FamilyListItem item = new FamilyListItem(
                20L,
                10L,
                0,
                "医保卡",
                null,
                null,
                checked,
                checked ? now : null,
                now,
                now);
        return new FamilyList(
                10L,
                1L,
                "体检材料",
                "medical",
                LocalDate.parse("2026-07-26"),
                status,
                "manual",
                null,
                "private",
                "completed".equals(status) ? now : null,
                now,
                now,
                List.of(item));
    }
}
