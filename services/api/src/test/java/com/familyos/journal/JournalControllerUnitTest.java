package com.familyos.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.auth.consumer.CurrentSubjectResolver;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class JournalControllerUnitTest {

    @Test
    void listDateRangeUsesInclusiveToAtApiBoundary() {
        JournalService service = mock(JournalService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        JournalController controller = new JournalController(service, families, mock(CurrentSubjectResolver.class), fixedClock());
        LocalDate from = LocalDate.parse("2026-06-01");
        LocalDate to = LocalDate.parse("2026-06-07");
        List<DailyJournal> expected = List.of();

        when(families.single()).thenReturn(family("Asia/Shanghai"));
        when(service.recent(1L, from, to.plusDays(1))).thenReturn(expected);

        List<DailyJournal> result = controller.list(null, from, to, 7);

        assertThat(result).isEqualTo(expected);
        verify(service).recent(1L, from, to.plusDays(1));
    }

    @Test
    void listRejectsIncompleteDateRange() {
        JournalController controller = new JournalController(mock(JournalService.class), familyRepository(), mock(CurrentSubjectResolver.class), fixedClock());

        assertThatThrownBy(() -> controller.list(null, LocalDate.parse("2026-06-01"), null, 7))
                .isInstanceOf(BusinessException.class)
                .hasMessage("from 和 to 不能为空");
    }

    @Test
    void listRejectsInvertedDateRange() {
        JournalController controller = new JournalController(mock(JournalService.class), familyRepository(), mock(CurrentSubjectResolver.class), fixedClock());

        assertThatThrownBy(() -> controller.list(null, LocalDate.parse("2026-06-07"), LocalDate.parse("2026-06-01"), 7))
                .isInstanceOf(BusinessException.class)
                .hasMessage("to 不能早于 from");
    }

    @Test
    void listWithoutDateRangeUsesFamilyTimezoneRecentWindow() {
        JournalService service = mock(JournalService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        JournalController controller = new JournalController(service, families, mock(CurrentSubjectResolver.class), fixedClock());
        List<DailyJournal> expected = List.of();

        when(families.single()).thenReturn(family("Asia/Shanghai"));
        when(service.recent(1L, LocalDate.parse("2026-06-17"), LocalDate.parse("2026-06-20")))
                .thenReturn(expected);

        List<DailyJournal> result = controller.list(null, null, null, 3);

        assertThat(result).isEqualTo(expected);
        verify(service).recent(1L, LocalDate.parse("2026-06-17"), LocalDate.parse("2026-06-20"));
    }

    @Test
    void listRejectsInvalidRecentWindowDays() {
        JournalController controller = new JournalController(mock(JournalService.class), familyRepository(), mock(CurrentSubjectResolver.class), fixedClock());

        assertThatThrownBy(() -> controller.list(null, null, null, 0))
                .isInstanceOf(BusinessException.class)
                .hasMessage("days 必须在 1-31 之间");
    }

    @Test
    void recentDaysUsesFamilyTimezone() {
        JournalService service = mock(JournalService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        JournalController controller = new JournalController(service, families, mock(CurrentSubjectResolver.class), fixedClock());
        List<JournalDayStatus> expected = List.of(new JournalDayStatus(LocalDate.parse("2026-06-19"), 1, true));

        when(families.single()).thenReturn(family("Asia/Shanghai"));
        when(service.recentDays(1L, LocalDate.parse("2026-06-19"), 7)).thenReturn(expected);

        List<JournalDayStatus> result = controller.recentDays(7);

        assertThat(result).isEqualTo(expected);
        verify(service).recentDays(1L, LocalDate.parse("2026-06-19"), 7);
    }

    private static Family family(String timezone) {
        Instant now = Instant.parse("2026-06-18T16:30:00Z");
        return new Family(1L, "我的家庭", timezone, now, now);
    }

    private static FamilyRepository familyRepository() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.single()).thenReturn(family("Asia/Shanghai"));
        return families;
    }

    private static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC);
    }
}
