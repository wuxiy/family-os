package com.familyos.family;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class FamilyControllerUnitTest {

    @Test
    void updateRejectsInvalidTimezone() {
        FamilyRepository families = mock(FamilyRepository.class);
        FamilyController controller = new FamilyController(families, fixedClock());
        when(families.single()).thenReturn(family("Asia/Shanghai"));

        assertThatThrownBy(() -> controller.update(new FamilyUpdateRequest(null, "Mars/Base")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("家庭时区无效");
        verify(families, never()).save(any());
    }

    @Test
    void updateTrimsValidTimezoneAndUsesInjectedClock() {
        FamilyRepository families = mock(FamilyRepository.class);
        FamilyController controller = new FamilyController(families, fixedClock());
        when(families.single()).thenReturn(family("Asia/Shanghai"));
        when(families.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Family updated = controller.update(new FamilyUpdateRequest(" 家庭 A ", " America/Los_Angeles "));

        assertThat(updated.name()).isEqualTo("家庭 A");
        assertThat(updated.timezone()).isEqualTo("America/Los_Angeles");
        assertThat(updated.updatedAt()).isEqualTo(Instant.parse("2026-06-18T16:30:00Z"));
    }

    @Test
    void updateRejectsBlankName() {
        FamilyRepository families = mock(FamilyRepository.class);
        FamilyController controller = new FamilyController(families, fixedClock());
        when(families.single()).thenReturn(family("Asia/Shanghai"));

        assertThatThrownBy(() -> controller.update(new FamilyUpdateRequest("  ", "Asia/Shanghai")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("家庭名称不能为空");
        verify(families, never()).save(any());
    }

    private static Family family(String timezone) {
        Instant createdAt = Instant.parse("2026-06-01T00:00:00Z");
        return new Family(1L, "我的家庭", timezone, createdAt, createdAt);
    }

    private static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC);
    }
}
