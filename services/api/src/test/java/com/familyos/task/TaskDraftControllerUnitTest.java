package com.familyos.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TaskDraftControllerUnitTest {

    @Test
    void fromSuggestionDelegatesWithCurrentFamily() {
        TaskDraftService service = mock(TaskDraftService.class);
        TaskDraftController controller = new TaskDraftController(service, families());
        TaskDraft expected = draft("ai_suggestion", 30L);

        when(service.fromSuggestion(1L, 30L)).thenReturn(expected);

        assertThat(controller.fromSuggestion(30L)).isEqualTo(expected);

        verify(service).fromSuggestion(1L, 30L);
    }

    @Test
    void fromInboxDelegatesWithCurrentFamily() {
        TaskDraftService service = mock(TaskDraftService.class);
        TaskDraftController controller = new TaskDraftController(service, families());
        TaskDraftRequest request = new TaskDraftRequest("今晚开始睡前流程");
        TaskDraft expected = draft("ai_inbox", null);

        when(service.fromInbox(1L, request)).thenReturn(expected);

        assertThat(controller.fromInbox(request)).isEqualTo(expected);

        verify(service).fromInbox(1L, request);
    }

    private static FamilyRepository families() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.single()).thenReturn(new Family(
                1L,
                "我的家庭",
                "Asia/Shanghai",
                Instant.parse("2026-07-01T00:00:00Z"),
                Instant.parse("2026-07-01T00:00:00Z")));
        return families;
    }

    private static TaskDraft draft(String sourceType, Long sourceId) {
        return new TaskDraft(
                "任务",
                null,
                LocalDate.parse("2026-07-03"),
                null,
                null,
                "normal",
                sourceType,
                sourceId,
                0.8,
                null);
    }
}
