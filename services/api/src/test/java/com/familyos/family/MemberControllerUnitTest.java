package com.familyos.family;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.journal.JournalRepository;
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MemberControllerUnitTest {

    @Test
    void createNormalizesInputAndUsesInjectedClock() {
        MemberRepository members = mock(MemberRepository.class);
        FamilyRepository families = mock(FamilyRepository.class);
        MemberController controller = new MemberController(members, families, mock(JournalRepository.class), fixedClock());
        when(families.single()).thenReturn(family());
        when(members.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Member created = controller.create(new MemberRequest(" 爸爸 ", " father ",
                LocalDate.parse("1990-01-01"), "  喜欢周末做饭  "));

        assertThat(created.familyId()).isEqualTo(1L);
        assertThat(created.displayName()).isEqualTo("爸爸");
        assertThat(created.role()).isEqualTo("father");
        assertThat(created.birthDate()).isEqualTo(LocalDate.parse("1990-01-01"));
        assertThat(created.notes()).isEqualTo("喜欢周末做饭");
        assertThat(created.createdAt()).isEqualTo(Instant.parse("2026-06-18T16:30:00Z"));
        assertThat(created.updatedAt()).isEqualTo(Instant.parse("2026-06-18T16:30:00Z"));
    }

    @Test
    void updatePersistsBirthDateAndPreservesCreatedAt() {
        MemberRepository members = mock(MemberRepository.class);
        FamilyRepository families = familyRepository();
        MemberController controller = new MemberController(members, families, mock(JournalRepository.class), fixedClock());
        Instant createdAt = Instant.parse("2026-06-01T08:00:00Z");
        when(members.findById(2L)).thenReturn(Optional.of(new Member(2L, 1L, "孩子", "child",
                null, null, createdAt, createdAt)));
        when(members.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Member updated = controller.update(2L, new MemberRequest(" 孩子 ", " child ",
                LocalDate.parse("2020-05-20"), "  喜欢积木  "));

        assertThat(updated.id()).isEqualTo(2L);
        assertThat(updated.birthDate()).isEqualTo(LocalDate.parse("2020-05-20"));
        assertThat(updated.notes()).isEqualTo("喜欢积木");
        assertThat(updated.createdAt()).isEqualTo(createdAt);
        assertThat(updated.updatedAt()).isEqualTo(Instant.parse("2026-06-18T16:30:00Z"));
    }

    @Test
    void createRejectsBlankDisplayName() {
        MemberRepository members = mock(MemberRepository.class);
        MemberController controller = new MemberController(members, familyRepository(), mock(JournalRepository.class), fixedClock());

        assertThatThrownBy(() -> controller.create(new MemberRequest(" ", "father", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("成员名称不能为空");
        verify(members, never()).save(any());
    }

    @Test
    void createRejectsInvalidRole() {
        MemberRepository members = mock(MemberRepository.class);
        MemberController controller = new MemberController(members, familyRepository(), mock(JournalRepository.class), fixedClock());

        assertThatThrownBy(() -> controller.create(new MemberRequest("爸爸", "uncle", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("成员角色无效");
        verify(members, never()).save(any());
    }

    @Test
    void createRejectsFutureBirthDateInFamilyTimezone() {
        MemberRepository members = mock(MemberRepository.class);
        MemberController controller = new MemberController(members, familyRepository(), mock(JournalRepository.class), fixedClock());

        assertThatThrownBy(() -> controller.create(new MemberRequest("孩子", "child",
                LocalDate.parse("2026-06-20"), null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("成员生日不能晚于今天");
        verify(members, never()).save(any());
    }

    @Test
    void updateRejectsMemberOutsideCurrentFamily() {
        MemberRepository members = mock(MemberRepository.class);
        FamilyRepository families = familyRepository();
        MemberController controller = new MemberController(members, families, mock(JournalRepository.class), fixedClock());
        when(members.findById(9L)).thenReturn(Optional.of(new Member(9L, 99L, "别人", "other",
                null, null, Instant.EPOCH, Instant.EPOCH)));

        assertThatThrownBy(() -> controller.update(9L, new MemberRequest("爸爸", "father", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("家庭成员不存在");
        verify(members, never()).save(any());
    }

    @Test
    void deleteRejectsMemberReferencedByJournals() {
        MemberRepository members = mock(MemberRepository.class);
        JournalRepository journals = mock(JournalRepository.class);
        MemberController controller = new MemberController(members, familyRepository(), journals, fixedClock());
        when(members.findById(2L)).thenReturn(Optional.of(new Member(2L, 1L, "爸爸", "father",
                null, null, Instant.EPOCH, Instant.EPOCH)));
        when(journals.existsByFamilyIdAndMemberReference(1L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> controller.delete(2L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("成员已被记录引用，不能删除");
        verify(members, never()).deleteById(2L);
    }

    @Test
    void deleteRemovesUnreferencedMember() {
        MemberRepository members = mock(MemberRepository.class);
        JournalRepository journals = mock(JournalRepository.class);
        MemberController controller = new MemberController(members, familyRepository(), journals, fixedClock());
        when(members.findById(2L)).thenReturn(Optional.of(new Member(2L, 1L, "爸爸", "father",
                null, null, Instant.EPOCH, Instant.EPOCH)));

        controller.delete(2L);

        verify(members).deleteById(2L);
    }

    private static FamilyRepository familyRepository() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.single()).thenReturn(family());
        return families;
    }

    private static Family family() {
        Instant createdAt = Instant.parse("2026-06-01T00:00:00Z");
        return new Family(1L, "我的家庭", "Asia/Shanghai", createdAt, createdAt);
    }

    private static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC);
    }
}
