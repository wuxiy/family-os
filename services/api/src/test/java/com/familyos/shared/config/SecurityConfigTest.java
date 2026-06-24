package com.familyos.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

class SecurityConfigTest {

    @Test
    void unauthorizedResponseUsesApiErrorShape() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        SecurityConfig.writeUnauthorized(response);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).isEqualTo("application/json;charset=UTF-8");
        assertThat(response.getContentAsString()).contains("\"code\":\"UNAUTHORIZED\"");
        assertThat(response.getContentAsString()).contains("\"retryable\":false");
    }
}
