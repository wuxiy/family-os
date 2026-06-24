package com.familyos.memory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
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
import org.junit.jupiter.api.Test;

class MemoryServiceUnitTest {

    @Test
    void updateMemoryPreservesMissingFieldsAndUsesClock() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = new MemoryService(candidates, memories, familyRepository(), fixedClock());
        FamilyMemory existing = memory();

        when(memories.findById(10L)).thenReturn(Optional.of(existing));
        when(memories.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyMemory updated = service.updateMemory(10L, new MemoryUpdateRequest(
                "  新标题  ",
                "  新内容  ",
                java.util.Arrays.asList(" 育儿 ", "记忆", "育儿", " ", null),
                LocalDate.parse("2026-06-19"),
                " private "));

        assertThat(updated.title()).isEqualTo("新标题");
        assertThat(updated.content()).isEqualTo("新内容");
        assertThat(updated.tags()).containsExactly("育儿", "记忆");
        assertThat(updated.occurredDate()).isEqualTo(LocalDate.parse("2026-06-19"));
        assertThat(updated.sensitivityLevel()).isEqualTo("private");
        assertThat(updated.updatedAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
    }

    @Test
    void updateMemoryRejectsBlankContent() {
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = new MemoryService(mock(CandidateRepository.class), memories, mock(FamilyRepository.class), fixedClock());
        when(memories.findById(10L)).thenReturn(Optional.of(memory()));

        assertThatThrownBy(() -> service.updateMemory(10L, new MemoryUpdateRequest(null, " ", null, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("标题和内容不能为空");
    }

    @Test
    void updateMemoryRejectsFutureOccurredDateInFamilyTimezone() {
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = new MemoryService(mock(CandidateRepository.class), memories, familyRepository(), fixedClock());
        when(memories.findById(10L)).thenReturn(Optional.of(memory()));

        assertThatThrownBy(() -> service.updateMemory(10L, new MemoryUpdateRequest(
                        null, null, null, LocalDate.parse("2026-06-20"), null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("发生日期不能晚于今天");
        verify(memories, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void patchCandidateTrimsTitleAndContent() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryService service = new MemoryService(candidates, mock(MemoryRepository.class), mock(FamilyRepository.class), fixedClock());
        MemoryCandidate existing = candidate();

        when(candidates.findById(20L)).thenReturn(Optional.of(existing));
        when(candidates.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        MemoryCandidate updated = service.patch(20L, new CandidatePatchRequest(null, "  新候选  ", "  新内容  "));

        assertThat(updated.title()).isEqualTo("新候选");
        assertThat(updated.content()).isEqualTo("新内容");
        assertThat(updated.status()).isEqualTo("pending");
        assertThat(updated.updatedAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
    }

    @Test
    void patchCandidateTrimsStatus() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryService service = new MemoryService(candidates, mock(MemoryRepository.class), mock(FamilyRepository.class), fixedClock());
        MemoryCandidate existing = candidate();

        when(candidates.findById(20L)).thenReturn(Optional.of(existing));
        when(candidates.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        MemoryCandidate updated = service.patch(20L, new CandidatePatchRequest(" rejected ", null, null));

        assertThat(updated.status()).isEqualTo("rejected");
    }

    @Test
    void patchCandidateRejectsBlankTitle() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryService service = new MemoryService(candidates, mock(MemoryRepository.class), mock(FamilyRepository.class), fixedClock());
        when(candidates.findById(20L)).thenReturn(Optional.of(candidate()));

        assertThatThrownBy(() -> service.patch(20L, new CandidatePatchRequest(null, " ", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("候选标题不能为空");
    }

    @Test
    void patchCandidateRejectsProcessedCandidate() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryService service = new MemoryService(candidates, mock(MemoryRepository.class), mock(FamilyRepository.class), fixedClock());
        when(candidates.findById(20L)).thenReturn(Optional.of(candidate("confirmed")));

        assertThatThrownBy(() -> service.patch(20L, new CandidatePatchRequest("rejected", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("候选已处理，不能编辑");
        verify(candidates, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void confirmSensitiveCandidateRequiresExplicitConfirmation() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = new MemoryService(candidates, memories, mock(FamilyRepository.class), fixedClock());

        when(candidates.findById(20L)).thenReturn(Optional.of(candidate("pending", "sensitive")));

        assertThatThrownBy(() -> service.confirm(20L, false))
                .isInstanceOf(BusinessException.class)
                .hasMessage("敏感候选需要二次确认");
        verify(memories, never()).save(org.mockito.ArgumentMatchers.any());
        verify(candidates, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void confirmSensitiveCandidateWhenExplicitlyConfirmed() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = new MemoryService(candidates, memories, mock(FamilyRepository.class), fixedClock());

        when(candidates.findById(20L)).thenReturn(Optional.of(candidate("pending", "sensitive")));
        when(memories.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> withMemoryId(invocation.getArgument(0)));
        when(candidates.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyMemory memory = service.confirm(20L, true);

        assertThat(memory.id()).isEqualTo(10L);
        assertThat(memory.sensitivityLevel()).isEqualTo("sensitive");
        verify(candidates).save(org.mockito.ArgumentMatchers.argThat(candidate -> "confirmed".equals(candidate.status())));
    }

    @Test
    void deleteMemoryRequiresExistingMemory() {
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = new MemoryService(mock(CandidateRepository.class), memories, mock(FamilyRepository.class), fixedClock());
        when(memories.findById(10L)).thenReturn(Optional.of(memory()));

        service.deleteMemory(10L);

        verify(memories).deleteById(10L);
    }

    private static FamilyMemory memory() {
        Instant createdAt = Instant.parse("2026-06-18T08:00:00Z");
        return new FamilyMemory(
                10L,
                1L,
                20L,
                "旧标题",
                "旧内容",
                List.of(),
                LocalDate.parse("2026-06-19"),
                "normal",
                createdAt,
                createdAt);
    }

    private static MemoryCandidate candidate() {
        return candidate("pending");
    }

    private static MemoryCandidate candidate(String status) {
        return candidate(status, "normal");
    }

    private static MemoryCandidate candidate(String status, String sensitivity) {
        Instant createdAt = Instant.parse("2026-06-18T08:00:00Z");
        return new MemoryCandidate(
                20L,
                1L,
                30L,
                LocalDate.parse("2026-06-18"),
                List.of(1L),
                "旧候选",
                "旧内容",
                "值得保存",
                sensitivity,
                status,
                createdAt,
                createdAt);
    }

    private static FamilyMemory withMemoryId(FamilyMemory memory) {
        return new FamilyMemory(
                10L,
                memory.familyId(),
                memory.sourceCandidateId(),
                memory.title(),
                memory.content(),
                memory.tags(),
                memory.occurredDate(),
                memory.sensitivityLevel(),
                memory.createdAt(),
                memory.updatedAt());
    }

    private static FamilyRepository familyRepository() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.findById(1L)).thenReturn(Optional.of(family()));
        return families;
    }

    private static Family family() {
        Instant createdAt = Instant.parse("2026-06-01T00:00:00Z");
        return new Family(1L, "我的家庭", "Asia/Shanghai", createdAt, createdAt);
    }

    private static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-06-19T08:00:00Z"), ZoneOffset.UTC);
    }
}
