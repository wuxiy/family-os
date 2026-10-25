package com.familyos.search;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search")
public class SearchController {

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 50;

    private final SearchService service;

    public SearchController(SearchService service) {
        this.service = service;
    }

    @GetMapping
    public SearchResponse search(
            @RequestParam String q,
            @RequestParam(required = false) String types,
            @RequestParam(required = false) Integer limit) {
        if (q == null || q.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "搜索内容不能为空");
        }
        int pageSize = limit == null ? DEFAULT_LIMIT : Math.min(Math.max(limit, 1), MAX_LIMIT);
        return service.search(q, parseTypes(types), pageSize);
    }

    private static List<String> parseTypes(String types) {
        if (types == null || types.isBlank()) {
            return List.of();
        }
        Set<String> parsed = new LinkedHashSet<>();
        for (String value : types.split(",")) {
            String type = value.trim();
            if (type.isEmpty()) {
                continue;
            }
            if (!SearchService.TYPE_BRANCHES.containsKey(type)) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "未知的搜索类型: " + type);
            }
            parsed.add(type);
        }
        return List.copyOf(parsed);
    }
}
