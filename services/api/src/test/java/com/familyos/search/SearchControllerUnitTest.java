package com.familyos.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.shared.web.BusinessException;
import java.util.List;
import org.junit.jupiter.api.Test;

class SearchControllerUnitTest {

    private final SearchService service = mock(SearchService.class);
    private final SearchController controller = new SearchController(service);

    @Test
    void blankQueryIsRejected() {
        assertThatThrownBy(() -> controller.search("  ", null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("搜索内容不能为空");
    }

    @Test
    void limitDefaultsToTwentyAndClampsToFifty() {
        when(service.search(any(), anyList(), anyInt()))
                .thenReturn(new SearchResponse("x", List.of()));

        controller.search("x", null, null);
        verify(service).search(any(), anyList(), eq(20));

        controller.search("x", null, 500);
        verify(service).search(any(), anyList(), eq(50));

        controller.search("x", null, 0);
        verify(service).search(any(), anyList(), eq(1));
    }

    @Test
    void unknownTypeIsRejected() {
        assertThatThrownBy(() -> controller.search("x", "task,unknown", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("未知的搜索类型");
    }

    @Test
    void typesParseToDeduplicatedList() {
        when(service.search(any(), anyList(), anyInt()))
                .thenReturn(new SearchResponse("x", List.of()));

        controller.search("x", " task , memory , memory ", null);

        verify(service).search(any(), eq(List.of("task", "memory")), anyInt());
    }
}
