package com.familyos.family;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/families")
public class FamilyController {
    private static final int FAMILY_NAME_MAX_LENGTH = 40;

    private final FamilyRepository families;
    private final Clock clock;

    public FamilyController(FamilyRepository families, Clock clock) {
        this.families = families;
        this.clock = clock;
    }

    @GetMapping("/me")
    public Family me() {
        return families.single();
    }

    @PutMapping("/me")
    public Family update(@RequestBody FamilyUpdateRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭信息不能为空");
        }
        Family existing = families.single();
        String name = normalizeName(req.name(), existing.name());
        String timezone = normalizeTimezone(req.timezone(), existing.timezone());
        return families.save(new Family(existing.id(), name, timezone, existing.createdAt(), Instant.now(clock)));
    }

    private static String normalizeName(String requested, String fallback) {
        if (requested == null) {
            return fallback;
        }
        String name = requested.trim();
        if (name.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭名称不能为空");
        }
        if (name.length() > FAMILY_NAME_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭名称最多 40 字");
        }
        return name;
    }

    private static String normalizeTimezone(String requested, String fallback) {
        String timezone = requested == null || requested.isBlank() ? fallback : requested.trim();
        try {
            ZoneId.of(timezone);
            return timezone;
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }
}
