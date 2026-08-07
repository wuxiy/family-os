package com.familyos.timeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.shared.web.BusinessException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TimelineControllerUnitTest {

    private final TimelineService service = mock(TimelineService.class);
    private final TimelineController controller = new TimelineController(service);

    @Test
    void unknownTypeIsRejected() {
        assertThatThrownBy(() -> controller.page(null, null, "journal,unknown"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("未知的时间线类型");
    }

    @Test
    void limitIsClampedToHundred() {
        when(service.page(any(), any(), anyInt()))
                .thenReturn(new TimelineService.TimelinePage(List.of(), null, false));

        controller.page(null, 500, null);

        verify(service).page(any(), eq(Set.of()), eq(100));
    }

    @Test
    void defaultsUseTomorrowCursorAndFifty() {
        when(service.page(any(), any(), anyInt()))
                .thenReturn(new TimelineService.TimelinePage(List.of(), null, false));

        controller.page(null, null, null);

        verify(service).page(eq(LocalDate.now().plusDays(1)), eq(Set.of()), eq(50));
    }
}
