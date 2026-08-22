package com.familyos.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.familyos.activity.ActorRef;
import com.familyos.auth.consumer.CurrentSubject;
import com.familyos.auth.consumer.CurrentSubjectResolver;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class TaskControllerUnitTest {

    @Test
    void listDelegatesWithCurrentFamily() {
        TaskService service = mock(TaskService.class);
        FamilyRepository families = families();
        TaskController controller = new TaskController(service, families, ownerSubjectResolver());

        when(service.list(1L, "today", null, null)).thenReturn(List.of());

        assertThat(controller.list("today", null, null)).isEmpty();

        verify(service).list(1L, "today", null, null);
    }

    @Test
    void createDelegatesWithCurrentFamily() {
        TaskService service = mock(TaskService.class);
        TaskController controller = new TaskController(service, families(), ownerSubjectResolver());
        TaskRequest request = new TaskRequest("任务", null, null, null, null, "manual", null, "normal");
        FamilyTask expected = task();

        when(service.create(1L, request, ActorRef.owner())).thenReturn(expected);

        assertThat(controller.create(request)).isEqualTo(expected);

        verify(service).create(1L, request, ActorRef.owner());
    }

    @Test
    void completeDelegatesWithCurrentFamily() {
        TaskService service = mock(TaskService.class);
        TaskController controller = new TaskController(service, families(), ownerSubjectResolver());
        TaskFeedbackRequest request = new TaskFeedbackRequest(5, "有用");
        FamilyTask expected = task();

        when(service.complete(1L, 10L, request, ActorRef.owner())).thenReturn(expected);

        assertThat(controller.complete(10L, request)).isEqualTo(expected);

        verify(service).complete(1L, 10L, request, ActorRef.owner());
    }

    @Test
    void taskRequestAcceptsSnakeCaseJsonFields() throws Exception {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

        TaskRequest request = mapper.readValue("""
                {
                  "title": "任务",
                  "assigned_member_id": 2,
                  "due_date": "2026-07-03",
                  "due_time": "20:00:00",
                  "source_type": "ai_suggestion",
                  "source_id": 30,
                  "sensitivity_level": "private"
                }
                """, TaskRequest.class);

        assertThat(request.assignedMemberId()).isEqualTo(2L);
        assertThat(request.dueDate()).isEqualTo(LocalDate.parse("2026-07-03"));
        assertThat(request.dueTime()).isEqualTo(LocalTime.parse("20:00:00"));
        assertThat(request.sourceType()).isEqualTo("ai_suggestion");
        assertThat(request.sourceId()).isEqualTo(30L);
        assertThat(request.sensitivityLevel()).isEqualTo("private");
    }

    private static CurrentSubjectResolver ownerSubjectResolver() {
        CurrentSubjectResolver subjects = mock(CurrentSubjectResolver.class);
        when(subjects.current()).thenReturn(new CurrentSubject.OwnerSubject(1L));
        return subjects;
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

    private static FamilyTask task() {
        Instant now = Instant.parse("2026-07-01T00:00:00Z");
        return new FamilyTask(
                10L,
                1L,
                "任务",
                null,
                null,
                null,
                null,
                "pending",
                "manual",
                null,
                "normal",
                null,
                null,
                now,
                now);
    }
}
