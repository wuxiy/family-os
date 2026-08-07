package com.familyos.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "familyos.owner-password=secret",
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver"
})
class AuthControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    LoginAttemptGuard guard;

    @BeforeEach
    void unlockAccount() {
        guard.reset();
        if (StpUtil.isDisable(AuthController.OWNER_ID)) {
            StpUtil.untieDisable(AuthController.OWNER_ID);
        }
    }

    @Test
    void loginWithCorrectPasswordSetsCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/login").content("{\"password\":\"secret\"}")
                        .contentType("application/json"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("familyos_token"))
                .andExpect(cookie().httpOnly("familyos_token", true));
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        mvc.perform(post("/api/v1/auth/login").content("{\"password\":\"nope\"}")
                        .contentType("application/json"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accountLocksAfterRepeatedFailures() throws Exception {
        for (int i = 0; i < LoginAttemptGuard.MAX_FAILURES; i++) {
            mvc.perform(post("/api/v1/auth/login").content("{\"password\":\"nope\"}")
                            .contentType("application/json"))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/v1/auth/login").content("{\"password\":\"secret\"}")
                        .contentType("application/json"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("账号已锁定")));
    }

    @Test
    void logoutRevokesSessionServerSide() throws Exception {
        MvcResult login = mvc.perform(post("/api/v1/auth/login").content("{\"password\":\"secret\"}")
                        .contentType("application/json"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie session = login.getResponse().getCookie("familyos_token");
        assertThat(session).isNotNull();

        // Authenticated requests pass the filter (any non-401 status proves auth passed).
        mvc.perform(get("/api/v1/members").cookie(session))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isNotEqualTo(401));

        mvc.perform(post("/api/v1/auth/logout").cookie(session))
                .andExpect(status().isOk());

        // The same cookie must be rejected after logout: the session was revoked server-side.
        mvc.perform(get("/api/v1/members").cookie(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointRejectsMissingCookieWithApiErrorShape() throws Exception {
        mvc.perform(get("/api/v1/members"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("""
                        {"code":"UNAUTHORIZED","message":"需要先登录","retryable":false}
                        """));
    }
}
