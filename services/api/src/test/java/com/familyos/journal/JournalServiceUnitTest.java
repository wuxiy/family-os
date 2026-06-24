package com.familyos.journal;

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
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

class JournalServiceUnitTest {

    @Test
    void recentDaysUsesInclusiveSevenDayWindowEndingToday() {
        JournalRepository journals = mock(JournalRepository.class);
        JournalService service = service(journals);
        LocalDate today = LocalDate.parse("2026-06-19");
        List<JournalDayStatus> expected = List.of(
                new JournalDayStatus(LocalDate.parse("2026-06-13"), 0, false),
                new JournalDayStatus(today, 2, true));

        when(journals.countByDateBetween(1L, LocalDate.parse("2026-06-13"), LocalDate.parse("2026-06-20")))
                .thenReturn(expected);

        List<JournalDayStatus> result = service.recentDays(1L, today, 7);

        assertThat(result).isEqualTo(expected);
        verify(journals).countByDateBetween(1L, LocalDate.parse("2026-06-13"), LocalDate.parse("2026-06-20"));
    }

    @Test
    void recentDaysRejectsOutOfRangeDays() {
        JournalService service = service(mock(JournalRepository.class));

        assertThatThrownBy(() -> service.recentDays(1L, LocalDate.parse("2026-06-19"), 0))
                .isInstanceOf(BusinessException.class)
                .hasMessage("days 必须在 1-31 之间");
        assertThatThrownBy(() -> service.recentDays(1L, LocalDate.parse("2026-06-19"), 32))
                .isInstanceOf(BusinessException.class)
                .hasMessage("days 必须在 1-31 之间");
    }

    @Test
    void createValidatesAndNormalizesJournalInput() {
        JournalRepository journals = mock(JournalRepository.class);
        MemberRepository members = members(2L, 3L);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        JournalService service = new JournalService(journals, members, familyRepository(), jdbc, fixedClock());
        when(journals.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<DailyJournal> captor = ArgumentCaptor.forClass(DailyJournal.class);

        service.create(1L, new JournalRequest(
                LocalDate.parse("2026-06-19"),
                null,
                "  今天孩子主动说谢谢  ",
                Arrays.asList(2L, 2L, null, 3L),
                List.of(" 育儿 ", "育儿", "记忆"),
                " happy ",
                true,
                "  值得保存  ",
                "  明天继续回应  ",
                " private ",
                null,
                null));

        verify(journals).insert(captor.capture());
        DailyJournal journal = captor.getValue();
        assertThat(journal.content()).isEqualTo("今天孩子主动说谢谢");
        assertThat(journal.involvedMemberIds()).containsExactly(2L, 3L);
        assertThat(journal.tags()).containsExactly("育儿", "记忆");
        assertThat(journal.mood()).isEqualTo("happy");
        assertThat(journal.memorableMoment()).isEqualTo("值得保存");
        assertThat(journal.tomorrowAttention()).isEqualTo("明天继续回应");
        assertThat(journal.sensitivityLevel()).isEqualTo("private");
        assertThat(journal.aiAllowed()).isTrue();
        assertThat(journal.memoryCandidateAllowed()).isTrue();
        assertThat(journal.createdAt()).isEqualTo(Instant.parse("2026-06-18T16:30:00Z"));
        assertThat(journal.updatedAt()).isEqualTo(Instant.parse("2026-06-18T16:30:00Z"));
    }

    @Test
    void createNormalizesMemoryCandidatePermissionWhenAiIsDisabled() {
        JournalRepository journals = mock(JournalRepository.class);
        JournalService service = new JournalService(journals, members(), familyRepository(), mock(JdbcTemplate.class), fixedClock());
        when(journals.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<DailyJournal> captor = ArgumentCaptor.forClass(DailyJournal.class);

        service.create(1L, new JournalRequest(
                LocalDate.parse("2026-06-19"),
                null,
                "这是一条仅本地保存的记录",
                List.of(),
                List.of(),
                null,
                false,
                null,
                null,
                "private",
                false,
                true));

        verify(journals).insert(captor.capture());
        assertThat(captor.getValue().aiAllowed()).isFalse();
        assertThat(captor.getValue().memoryCandidateAllowed()).isFalse();
    }

    @Test
    void createRejectsInvalidJournalInput() {
        JournalService service = service(mock(JournalRepository.class));

        assertThatThrownBy(() -> service.create(1L, validRequest(null, " ")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("记录内容不能为空");
        assertThatThrownBy(() -> service.create(1L, new JournalRequest(
                LocalDate.parse("2026-06-19"), null, "内容", List.of(), List.of("未知"),
                null, false, null, null, "normal", true, true)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("场景标签无效");
        assertThatThrownBy(() -> service.create(1L, new JournalRequest(
                LocalDate.parse("2026-06-19"), null, "内容", List.of(), List.of(),
                "unknown", false, null, null, "normal", true, true)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("情绪状态无效");
    }

    @Test
    void createRejectsFutureJournalDateInFamilyTimezone() {
        JournalRepository journals = mock(JournalRepository.class);
        JournalService service = new JournalService(journals, members(), familyRepository(), mock(JdbcTemplate.class), fixedClock());

        assertThatThrownBy(() -> service.create(1L, validRequest(LocalDate.parse("2026-06-20"), "内容")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("记录日期不能晚于今天");
        verify(journals, never()).insert(any());
    }

    @Test
    void createRejectsUnknownMemberReferences() {
        JournalService service = new JournalService(
                mock(JournalRepository.class),
                members(2L),
                familyRepository(),
                mock(JdbcTemplate.class),
                fixedClock());

        assertThatThrownBy(() -> service.create(1L, new JournalRequest(
                LocalDate.parse("2026-06-19"), 99L, "内容", List.of(2L),
                List.of(), null, false, null, null, "normal", true, true)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("记录人不属于当前家庭");
        assertThatThrownBy(() -> service.create(1L, new JournalRequest(
                LocalDate.parse("2026-06-19"), null, "内容", List.of(2L, 99L),
                List.of(), null, false, null, null, "normal", true, true)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("涉及成员不属于当前家庭");
    }

    private static JournalRequest validRequest(LocalDate date, String content) {
        return new JournalRequest(
                date == null ? LocalDate.parse("2026-06-19") : date,
                null,
                content,
                List.of(),
                List.of(),
                null,
                false,
                null,
                null,
                "normal",
                true,
                true);
    }

    private static JournalService service(JournalRepository journals) {
        return new JournalService(journals, members(), familyRepository(), mock(JdbcTemplate.class), fixedClock());
    }

    private static MemberRepository members(Long... ids) {
        MemberRepository members = mock(MemberRepository.class);
        when(members.findByFamilyId(1L)).thenReturn(List.of(ids).stream()
                .map(id -> new Member(id, 1L, "成员" + id, "other", null, null, Instant.EPOCH, Instant.EPOCH))
                .toList());
        return members;
    }

    private static FamilyRepository familyRepository() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.findById(1L)).thenReturn(java.util.Optional.of(family()));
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
