package com.familyos.ai;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class PromptLoader {
    private final String dailySummaryVersion;

    public PromptLoader(@Value("${familyos.ai.prompt.daily-summary.version:v1}") String dailySummaryVersion) {
        this.dailySummaryVersion = dailySummaryVersion;
    }

    public String dailySummary() {
        String path = "prompts/daily-family-summary/" + dailySummaryVersion + ".st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String version() {
        return dailySummaryVersion;
    }
}
