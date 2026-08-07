package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "familyos.owner-password=test-secret",
        "familyos.ai.cloud-allowed=true"
})
// Ordered: the jdbc:tc container database is shared, and the first test must
// observe the lazy seed before the second one flips the value.
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CloudPermissionTest {

    @Autowired
    CloudPermission cloudPermission;

    @Test
    @Order(1)
    void firstReadSeedsFromEnvironmentDefault() {
        assertThat(cloudPermission.isAllowed()).isTrue();
    }

    @Test
    @Order(2)
    void disablingBlocksRequireAllowedAndReenablingRestores() {
        cloudPermission.setAllowed(false);
        assertThat(cloudPermission.isAllowed()).isFalse();
        assertThatThrownBy(cloudPermission::requireAllowed)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.CLOUD_MODEL_DISABLED);

        cloudPermission.setAllowed(true);
        assertThat(cloudPermission.isAllowed()).isTrue();
        cloudPermission.requireAllowed();
    }
}
