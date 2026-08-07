package com.familyos.timeline;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/timeline")
public class TimelineController {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    private final TimelineService service;

    public TimelineController(TimelineService service) {
        this.service = service;
    }

    @GetMapping
    public TimelineService.TimelinePage page(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate before,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String types) {
        LocalDate cursor = before == null ? LocalDate.now().plusDays(1) : before;
        int pageSize = limit == null ? DEFAULT_LIMIT : Math.min(Math.max(limit, 1), MAX_LIMIT);
        return service.page(cursor, parseTypes(types), pageSize);
    }

    private static Set<String> parseTypes(String types) {
        if (types == null || types.isBlank()) {
            return Set.of();
        }
        Set<String> parsed = Arrays.stream(types.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (String type : parsed) {
            if (!TimelineService.ALL_TYPES.contains(type)) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "未知的时间线类型: " + type);
            }
        }
        return parsed;
    }
}
