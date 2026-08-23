package com.familyos.shared.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * CEND-AUD-002：C 端默认关闭时，/features 常驻可用并如实返回 false，
 * 邀请码端点不注册（404）。Web 据此不发起邀请码请求。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "familyos.owner-password=secret",
        "spring.profiles.active=test",
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver"
})
class FeatureGateDisabledIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void disabledByDefaultExposesFeaturesWithoutCEndEndpoints() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json").content("{\"password\":\"secret\"}"))
                .andExpect(status().isOk()).andReturn();
        jakarta.servlet.http.Cookie ownerCookie = result.getResponse().getCookie("familyos_token");

        mvc.perform(get("/api/v1/features").cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cEndEnabled").value(false));

        mvc.perform(get("/api/v1/invite-codes").cookie(ownerCookie))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/invite-codes").cookie(ownerCookie)
                        .contentType("application/json").content("{\"memberId\":1}"))
                .andExpect(status().isNotFound());
    }
}
