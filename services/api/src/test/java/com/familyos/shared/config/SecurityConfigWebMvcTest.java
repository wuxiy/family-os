package com.familyos.shared.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.familyos.auth.SessionToken;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(
        controllers = SecurityConfigWebMvcTest.ProtectedProbeController.class,
        useDefaultFilters = false
)
@Import({
        SecurityConfig.class,
        SessionToken.class,
        SecurityConfigWebMvcTest.ProtectedProbeController.class
})
class SecurityConfigWebMvcTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    SessionToken sessionToken;

    @Test
    void protectedApiRejectsMissingCookie() throws Exception {
        mvc.perform(get("/api/v1/probe"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("""
                        {"code":"UNAUTHORIZED","message":"需要先登录","retryable":false}
                        """));
    }

    @Test
    void protectedApiRejectsInvalidCookie() throws Exception {
        mvc.perform(get("/api/v1/probe").cookie(new Cookie("familyos_token", "wrong-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("""
                        {"code":"UNAUTHORIZED","message":"需要先登录","retryable":false}
                        """));
    }

    @Test
    void protectedApiAllowsValidSessionCookie() throws Exception {
        mvc.perform(get("/api/v1/probe").cookie(new Cookie("familyos_token", sessionToken.value())))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }

    @RestController
    @RequestMapping("/api/v1/probe")
    public static class ProtectedProbeController {
        @GetMapping
        String get() {
            return "ok";
        }
    }
}
