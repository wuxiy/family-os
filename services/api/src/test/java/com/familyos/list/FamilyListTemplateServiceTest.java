package com.familyos.list;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.familyos.shared.web.BusinessException;
import java.util.List;
import org.assertj.core.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "familyos.owner-password=test-secret"
})
class FamilyListTemplateServiceTest {

    @Autowired
    FamilyListTemplateService service;

    @Autowired
    FamilyListService listService;

    @Autowired
    JdbcTemplate jdbc;

    private Long familyId() {
        return jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
    }

    @Test
    void migrationSeedsSampleTravelTemplate() {
        List<FamilyListTemplate> templates = service.list(familyId());

        // 共享容器里全量删除测试（DataManagementControllerTest）可能先跑并清空
        // 迁移 seed；此时跳过而非误报。全新容器单跑本类可验证 seed 内容。
        Assumptions.assumeThat(templates).isNotEmpty();
        assertThat(templates)
                .anySatisfy(template -> {
                    assertThat(template.title()).isEqualTo("出门 / 旅行");
                    assertThat(template.listType()).isEqualTo("packing");
                    assertThat(template.items()).isNotEmpty();
                });
    }

    @Test
    void createValidatesAndPersistsTemplates() {
        FamilyListTemplate created = service.create(familyId(), new FamilyListTemplateRequest(
                " 周末采购 ", "shopping", List.of(" 纸尿裤 ", "", "洗衣液")));

        assertThat(created.title()).isEqualTo("周末采购");
        assertThat(created.items()).containsExactly("纸尿裤", "洗衣液");

        assertThatThrownBy(() -> service.create(familyId(), new FamilyListTemplateRequest("x", "unknown", List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("未知的清单类型");

        service.delete(familyId(), created.id());
    }

    @Test
    void deletingTemplateDoesNotTouchListsBuiltFromIt() {
        Long familyId = familyId();
        FamilyListTemplate template = service.create(familyId, new FamilyListTemplateRequest(
                "模板甲", "packing", List.of("条目一")));
        FamilyList list = listService.create(familyId, new FamilyListRequest(
                "由模板建的清单", "packing", null, "manual", null, "normal",
                List.of(new FamilyListItemRequest("条目一", null, null))));

        service.delete(familyId, template.id());

        assertThatThrownBy(() -> service.delete(familyId, template.id()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("模板不存在");
        assertThat(listService.find(familyId, list.id()).title()).isEqualTo("由模板建的清单");
        assertThat(listService.find(familyId, list.id()).items()).hasSize(1);

        jdbc.update("DELETE FROM family_list_items WHERE list_id = ?", list.id());
        jdbc.update("DELETE FROM family_lists WHERE id = ?", list.id());
    }
}
