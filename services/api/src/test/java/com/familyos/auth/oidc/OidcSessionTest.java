package com.familyos.auth.oidc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.dev33.satoken.stp.StpUtil;
import com.familyos.auth.AuthController;
import com.familyos.auth.LoginAttemptGuard;
import com.familyos.auth.OwnerPasswordChecker;
import com.familyos.auth.consumer.MemberAccessInterceptor;
import com.familyos.auth.consumer.MemberAccessWebConfig;
import com.familyos.shared.config.SaTokenSecurityConfig;
import com.nimbusds.openid.connect.sdk.AuthenticationRequest;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jdbc.JdbcRepositoriesAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Real Sa-Token/filter/cookie integration without a database or real IdP. */
@SpringBootTest(classes = OidcSessionTest.TestApplication.class, properties = {
        "familyos.owner-password=test-family-password",
        "familyos.c-end.enabled=true",
        "sa-token.cookie.secure=true"
})
@AutoConfigureMockMvc
class OidcSessionTest {
    @Autowired MockMvc mvc;
    @Autowired OidcFlowTest.Fixture fixture;
    @Autowired LoginAttemptGuard guard;

    @BeforeEach void reset() {
        fixture.failure = "";
        fixture.tokenCalls = 0;
        guard.reset();
        if (StpUtil.isDisable("owner")) StpUtil.untieDisable("owner");
    }

    @Test void verifiedIdentityCreatesOriginalOwnerSessionAndLogoutRevokesOnlyThatSession() throws Exception {
        Cookie passwordSession = passwordLogin();
        var callback = complete(start(), null).andReturn();
        Cookie oidcSession = callback.getResponse().getCookie("familyos_token");
        assertThat(oidcSession).isNotNull();
        assertThat(oidcSession.getValue()).isNotEqualTo(passwordSession.getValue());
        assertThat(oidcSession.isHttpOnly()).isTrue();
        assertThat(oidcSession.getSecure()).isTrue();
        mvc.perform(get("/api/v1/test-subject").cookie(oidcSession))
                .andExpect(status().isOk()).andExpect(jsonPath("subject").value("owner"));
        mvc.perform(post("/api/v1/auth/logout").cookie(oidcSession)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/test-subject").cookie(oidcSession)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/test-subject").cookie(passwordSession)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/logout").cookie(passwordSession)).andExpect(status().isOk());
    }

    @Test void wrongSubjectCannotMintSessionAndCallbackCannotBeReplayed() throws Exception {
        var transaction = start();
        fixture.failure = "subject";
        complete(transaction, 403).andExpect(cookie().doesNotExist("familyos_token"));
        fixture.failure = "";
        complete(transaction, 403).andExpect(cookie().doesNotExist("familyos_token"));
    }

    @Test void missingBindingDuplicateParametersAndWrongMethodsStayClosed() throws Exception {
        var transaction = start();
        mvc.perform(get("/api/v1/auth/oidc/callback").param("state", transaction.state()).param("code", "synthetic-code"))
                .andExpect(status().isForbidden()).andExpect(cookie().doesNotExist("familyos_token"));
        var duplicate = start();
        mvc.perform(get("/api/v1/auth/oidc/callback").param("state", duplicate.state(), "other-state")
                        .param("code", "synthetic-code").cookie(duplicate.binding()))
                .andExpect(status().isForbidden()).andExpect(cookie().doesNotExist("familyos_token"));
        for (String route : new String[]{"config", "start", "callback"}) {
            mvc.perform(post("/api/v1/auth/oidc/" + route)).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/v1/auth/oidc/" + route + "/extra")).andExpect(status().isUnauthorized());
        }
        assertThat(fixture.tokenCalls).isZero();
    }

    @Test void providerOutageDoesNotMintSessionOrBreakPasswordRecovery() throws Exception {
        var transaction = start();
        fixture.failure = "token-unavailable";
        complete(transaction, 503).andExpect(cookie().doesNotExist("familyos_token"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("synthetic-code"))));
        Cookie passwordSession = passwordLogin();
        mvc.perform(get("/api/v1/test-subject").cookie(passwordSession)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/logout").cookie(passwordSession)).andExpect(status().isOk());
    }

    @Test void publicConfigurationIsUncachedAndProtectedApiStillRequiresSession() throws Exception {
        mvc.perform(get("/api/v1/auth/oidc/config")).andExpect(status().isOk())
                .andExpect(content().json("{\"enabled\":true}"))
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(get("/api/v1/test-subject")).andExpect(status().isUnauthorized());
    }

    @Test void memberTokenCanReachLoginButCannotGainOwnerPermissions() throws Exception {
        String token = StpUtil.getStpLogic().createLoginSession("member:99");
        try {
            mvc.perform(get("/api/v1/auth/oidc/config").header("familyos_token", token))
                    .andExpect(status().isOk());
            mvc.perform(get("/api/v1/test-subject").header("familyos_token", token))
                    .andExpect(status().isForbidden());
        } finally { StpUtil.logout("member:99"); }
    }

    @Test void authenticatedHeadCannotCreateALoginTransaction() throws Exception {
        Cookie session = passwordLogin();
        try {
            mvc.perform(head("/api/v1/auth/oidc/start").cookie(session))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(cookie().doesNotExist("__Host-familyos-oidc"));
        } finally { mvc.perform(post("/api/v1/auth/logout").cookie(session)); }
    }

    private Transaction start() throws Exception {
        var response = mvc.perform(get("/api/v1/auth/oidc/start")).andExpect(status().isFound())
                .andExpect(header().string("Referrer-Policy", "no-referrer")).andReturn().getResponse();
        fixture.auth = AuthenticationRequest.parse(URI.create(response.getRedirectedUrl()));
        Cookie binding = response.getCookie("__Host-familyos-oidc");
        assertThat(binding).isNotNull();
        assertThat(binding.getDomain()).isNull();
        assertThat(binding.getSecure()).isTrue();
        assertThat(binding.isHttpOnly()).isTrue();
        return new Transaction(fixture.auth.getState().getValue(), binding);
    }

    private org.springframework.test.web.servlet.ResultActions complete(Transaction transaction, Integer status) throws Exception {
        var result = mvc.perform(get("/api/v1/auth/oidc/callback").param("state", transaction.state())
                .param("code", "synthetic-code").cookie(transaction.binding()))
                .andExpect(cookie().maxAge("__Host-familyos-oidc", 0));
        if (status != null) return result.andExpect(status().is(status));
        return result.andExpect(status().isFound()).andExpect(redirectedUrl("/"));
    }

    private Cookie passwordLogin() throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"password\":\"test-family-password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("familyos_token");
    }

    private record Transaction(String state, Cookie binding) {}

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, JdbcRepositoriesAutoConfiguration.class, FlywayAutoConfiguration.class})
    @Import({SaTokenSecurityConfig.class, AuthController.class, MemberAccessInterceptor.class, MemberAccessWebConfig.class,
            com.familyos.shared.web.GlobalExceptionHandler.class})
    static class TestApplication {
        @Bean OidcFlowTest.Fixture fixture() throws Exception { return new OidcFlowTest.Fixture(); }
        @Bean OidcController oidcController(OidcFlowTest.Fixture fixture) {
            var settings = new OidcSettings(URI.create("https://idp.example/application/o/app/"), "test-client", "test-only-secret",
                    URI.create("https://app.example/api/v1/auth/oidc/callback"), "fixed-owner-subject", "", false, "__Host-familyos-oidc");
            return new OidcController(settings, new OidcFlow(settings, fixture, fixture.clock));
        }
        @Bean OwnerPasswordChecker passwordChecker() { return new OwnerPasswordChecker("test-family-password"); }
        @Bean LoginAttemptGuard guard() { return new LoginAttemptGuard(); }
        @Bean ProtectedController protectedController() { return new ProtectedController(); }
    }

    @RestController
    static class ProtectedController {
        @GetMapping("/api/v1/test-subject") Map<String, String> subject() {
            return Map.of("subject", StpUtil.getLoginIdAsString());
        }
    }
}
