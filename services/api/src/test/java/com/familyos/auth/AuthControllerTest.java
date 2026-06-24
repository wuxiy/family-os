package com.familyos.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "familyos.owner-password=secret",
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos"
})
class AuthControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void loginWithCorrectPasswordSetsCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/login").content("{\"password\":\"secret\"}")
                        .contentType("application/json"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("familyos_token"));
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        mvc.perform(post("/api/v1/auth/login").content("{\"password\":\"nope\"}")
                        .contentType("application/json"))
                .andExpect(status().isUnauthorized());
    }
}
