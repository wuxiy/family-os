package com.familyos.memory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.activity.ActorRef;
import com.familyos.auth.consumer.CurrentSubject;
import com.familyos.auth.consumer.CurrentSubjectResolver;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MemoryControllerUnitTest {

    @Test
    void candidatesValidatesStatus() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = mock(MemoryService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        MemoryController controller = new MemoryController(candidates, memories, service, families, ownerSubjectResolver());

        when(families.single()).thenReturn(family());
        when(candidates.findByFamilyIdAndStatus(1L, "pending")).thenReturn(List.of());

        assertThat(controller.candidates(" pending ")).isEmpty();
        verify(candidates).findByFamilyIdAndStatus(1L, "pending");

        assertThatThrownBy(() -> controller.candidates("archived"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("候选状态无效");
    }

    @Test
    void recentMemoriesBoundsLimit() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = mock(MemoryService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        MemoryController controller = new MemoryController(candidates, memories, service, families, ownerSubjectResolver());

        when(families.single()).thenReturn(family());
        when(memories.findByFamilyIdOrderByOccurredDateDesc(1L)).thenReturn(List.of(
                memory(1L, "第一条"),
                memory(2L, "第二条"),
                memory(3L, "第三条")));

        assertThat(controller.recentMemories(2))
                .extracting(FamilyMemory::title)
                .containsExactly("第一条", "第二条");
        assertThat(controller.recentMemories(0)).hasSize(1);
    }

    @Test
    void confirmPassesSensitiveConfirmationFlag() {
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        MemoryService service = mock(MemoryService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        MemoryController controller = new MemoryController(candidates, memories, service, families, ownerSubjectResolver());

        controller.confirm(20L, new MemoryController.ConfirmCandidateRequest(true));
        controller.confirm(21L, null);

        verify(service).confirm(20L, true, ActorRef.owner());
        verify(service).confirm(21L, false, ActorRef.owner());
    }

    private static CurrentSubjectResolver ownerSubjectResolver() {
        CurrentSubjectResolver subjects = mock(CurrentSubjectResolver.class);
        when(subjects.current()).thenReturn(new CurrentSubject.OwnerSubject(1L));
        return subjects;
    }

    private static Family family() {
        Instant now = Instant.parse("2026-06-19T00:00:00Z");
        return new Family(1L, "我的家庭", "Asia/Shanghai", now, now);
    }

    private static FamilyMemory memory(Long id, String title) {
        Instant now = Instant.parse("2026-06-19T00:00:00Z");
        return new FamilyMemory(
                id,
                1L,
                null,
                title,
                title + "内容",
                List.of("记忆"),
                LocalDate.parse("2026-06-19"),
                "normal",
                now,
                now);
    }
}
