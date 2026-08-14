package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.familyos.shared.web.BusinessException;
import org.junit.jupiter.api.Test;

class PromptLoaderUnitTest {

    @Test
    void loadsConfiguredV2PromptTemplate() {
        PromptLoader loader = new PromptLoader(" v2 ");

        String template = loader.load("daily-family-summary");

        assertThat(loader.version()).isEqualTo("v2");
        assertThat(template)
                .contains("{context}")
                .contains("{outputSchema}")
                .contains("明天真的愿意执行的一件事")
                .contains("sourceJournalIds");
    }

    @Test
    void loadsRollbackV1PromptTemplateWithCurrentOutputContract() {
        PromptLoader loader = new PromptLoader("v1");

        String template = loader.load("daily-family-summary");

        assertThat(loader.version()).isEqualTo("v1");
        assertThat(template)
                .contains("{context}")
                .contains("{outputSchema}")
                .contains("sourceJournalIds")
                .contains("boundary 固定为「不诊断，只建议关注或专业求助」");
    }

    @Test
    void blankPromptVersionFallsBackToDefaultV2() {
        PromptLoader loader = new PromptLoader(" ");

        assertThat(loader.version()).isEqualTo("v2");
    }

    @Test
    void rejectsPromptVersionPathTraversal() {
        assertThatThrownBy(() -> new PromptLoader("../application"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("prompt 版本无效: ../application");
    }

    @Test
    void reportsMissingPromptVersionAsBusinessError() {
        PromptLoader loader = new PromptLoader("v999");

        assertThatThrownBy(() -> loader.load("daily-family-summary"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("找不到 prompt 模板");
    }

    @Test
    void loadsTaskDraftPromptTemplate() {
        PromptLoader loader = new PromptLoader("v2");

        String template = loader.load("task-draft");

        assertThat(template)
                .contains("{context}")
                .contains("{outputSchema}")
                .contains("任务草稿")
                .contains("confidence");
    }

    @Test
    void loadsActionDraftPromptTemplate() {
        PromptLoader loader = new PromptLoader("v2");

        String template = loader.load("action-draft");

        assertThat(template)
                .contains("{context}")
                .contains("{outputSchema}")
                .contains("task、list、question")
                .contains("一次只返回一个对象");
    }
}
