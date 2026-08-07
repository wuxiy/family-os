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
    private static final String DEFAULT_VERSION = "v2";
    private static final String VERSION_PATTERN = "v\\d+";

    private final String dailySummaryVersion;

    public PromptLoader(@Value("${familyos.ai.prompt.daily-summary.version:v2}") String dailySummaryVersion) {
        this.dailySummaryVersion = normalizeVersion(dailySummaryVersion);
    }

    public String dailySummary() {
        String path = "prompts/daily-family-summary/" + dailySummaryVersion + ".st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String taskDraft() {
        String path = "prompts/task-draft/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String actionDraft() {
        String path = "prompts/action-draft/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String childRuleReview() {
        String path = "prompts/child-rule-review/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String childEntryDraft() {
        String path = "prompts/child-entry-draft/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String childRulePlaybook() {
        String path = "prompts/child-rule-playbook/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String childEveningReview() {
        String path = "prompts/child-evening-review/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String childWeeklyRuleReview() {
        String path = "prompts/child-weekly-rule-review/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String childEmotionCoRegulation() {
        String path = "prompts/child-emotion-co-regulation/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String childDecision() {
        String path = "prompts/child-decision/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String weeklyFamilyReport() {
        String path = "prompts/weekly-family-report/v1.st";
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "找不到 prompt 模板: " + path);
        }
    }

    public String version() {
        return dailySummaryVersion;
    }

    static String normalizeVersion(String version) {
        String normalized = version == null || version.isBlank() ? DEFAULT_VERSION : version.trim();
        if (!normalized.matches(VERSION_PATTERN)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "prompt 版本无效: " + normalized);
        }
        return normalized;
    }
}
