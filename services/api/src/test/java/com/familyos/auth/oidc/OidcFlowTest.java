package com.familyos.auth.oidc;

import static org.assertj.core.api.Assertions.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import com.nimbusds.oauth2.sdk.*;
import com.nimbusds.oauth2.sdk.http.*;
import com.nimbusds.oauth2.sdk.pkce.*;
import com.nimbusds.openid.connect.sdk.AuthenticationRequest;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

class OidcFlowTest {
  private static final String ISSUER = "https://idp.example/application/o/app/";
  private static final String CLIENT = "test-client";
  private static final String SECRET = "test-only-secret";
  private static final String OWNER = "fixed-owner-subject";
  private static final URI CALLBACK = URI.create("https://app.example/api/v1/auth/oidc/callback");
  private final OidcSettings settings = new OidcSettings(URI.create(ISSUER), CLIENT, SECRET, CALLBACK, OWNER, "", false, "__Host-test-oidc");

  @Test void validFlowUsesBoundStateNoncePkceAndConsumesOnce() throws Exception {
    var fixture = new Fixture();
    var flow = new OidcFlow(settings, fixture, fixture.clock);
    var start = fixture.start(flow);
    assertThat(start.location().getHost()).isEqualTo("idp.example");
    assertThat(fixture.auth.getCodeChallengeMethod()).isEqualTo(CodeChallengeMethod.S256);
    flow.complete(fixture.auth.getState().getValue(), start.binding(), "test-code", null);
    assertThat(fixture.tokenCalls).isEqualTo(1);
    assertStatus(() -> flow.complete(fixture.auth.getState().getValue(), start.binding(), "test-code", null), 403);
    assertThat(fixture.tokenCalls).isEqualTo(1);
  }

  @ParameterizedTest @ValueSource(strings = {"state", "binding", "missing-binding", "missing-code", "error", "expired"})
  void rejectsInvalidTransactionBeforeTokenExchange(String failure) throws Exception {
    var fixture = new Fixture();
    var flow = new OidcFlow(settings, fixture, fixture.clock);
    var start = fixture.start(flow);
    if ("expired".equals(failure)) fixture.clock.now = fixture.clock.now.plusSeconds(601);
    String state = "state".equals(failure) ? "invalid" : fixture.auth.getState().getValue();
    String binding = "binding".equals(failure) ? "invalid" : "missing-binding".equals(failure) ? null : start.binding();
    assertStatus(() -> flow.complete(state, binding, "missing-code".equals(failure) ? null : "test-code",
        "error".equals(failure) ? "access_denied" : null), 403);
    assertThat(fixture.tokenCalls).isZero();
  }

  @ParameterizedTest @ValueSource(strings = {"issuer", "audience", "azp", "multi-audience", "subject", "nonce",
      "expired", "future-iat", "old-iat", "future-nbf", "signature", "algorithm", "missing-id-token"})
  void rejectsInvalidTokens(String failure) throws Exception {
    var fixture = new Fixture();
    fixture.failure = failure;
    var flow = new OidcFlow(settings, fixture, fixture.clock);
    var start = fixture.start(flow);
    assertStatus(() -> flow.complete(fixture.auth.getState().getValue(), start.binding(), "test-code", null), 403);
    assertThat(fixture.tokenCalls).isEqualTo(1);
  }

  @Test void pendingStoreIsBoundedAndExpiredSlotsAreReclaimed() throws Exception {
    var fixture = new Fixture();
    var flow = new OidcFlow(settings, fixture, fixture.clock);
    for (int i = 0; i < OidcFlow.MAX_PENDING; i++) fixture.start(flow);
    assertStatus(flow::start, 503);
    fixture.clock.now = fixture.clock.now.plusSeconds(601);
    assertThat(flow.start()).isNotNull();
  }

  @ParameterizedTest @ValueSource(strings = {"metadata-issuer", "external-token", "metadata-unavailable", "missing-pkce"})
  void discoveryFailsClosedAndBacksOff(String failure) throws Exception {
    var fixture = new Fixture();
    fixture.failure = failure;
    var flow = new OidcFlow(settings, fixture, fixture.clock);
    assertStatus(flow::start, 503);
    assertStatus(flow::start, 503);
    assertThat(fixture.metadataCalls).isEqualTo(1);
  }

  @ParameterizedTest @ValueSource(strings = {"token-unavailable", "keys-unavailable"})
  void providerFailureConsumesTransaction(String failure) throws Exception {
    var fixture = new Fixture();
    var flow = new OidcFlow(settings, fixture, fixture.clock);
    var start = fixture.start(flow);
    fixture.failure = failure;
    assertStatus(() -> flow.complete(fixture.auth.getState().getValue(), start.binding(), "test-code", null), 503);
    assertStatus(() -> flow.complete(fixture.auth.getState().getValue(), start.binding(), "test-code", null), 403);
  }

  @Test void configurationDisablesCleanlyButPartialConfigurationFails() {
    var env = new MockEnvironment();
    assertThat(OidcSettings.load(env, "TEST_", "__Host-test").enabled()).isFalse();
    var disabled = new OidcFlow(OidcSettings.load(env, "TEST_", "__Host-test"), null, Clock.systemUTC());
    assertStatus(disabled::start, 404);
    env.setProperty("TEST_CLIENT_SECRET", SECRET);
    assertThatThrownBy(() -> OidcSettings.load(env, "TEST_", "__Host-test")).isInstanceOf(IllegalStateException.class).hasMessageNotContaining(SECRET);
  }

  @Test void secureConfigurationIsRequiredAndNeverPrinted() {
    var env = configured();
    assertThatThrownBy(() -> OidcSettings.load(env, "TEST_", "__Host-test")).isInstanceOf(IllegalStateException.class);
    env.setProperty("sa-token.cookie.secure", "true");
    var loaded = OidcSettings.load(env, "TEST_", "__Host-test");
    assertThat(loaded.toString()).doesNotContain(SECRET, OWNER, CLIENT);
    env.setProperty("sa-token.cookie.domain", ".example");
    assertThatThrownBy(() -> OidcSettings.load(env, "TEST_", "__Host-test")).isInstanceOf(IllegalStateException.class);
  }

  @ParameterizedTest @ValueSource(strings = {"http://idp.example/", "https://user@idp.example/", "https://idp.example:444/", "https://idp.example/?next=x", "https://idp.example/#x"})
  void rejectsUnsafeEndpoints(String uri) {
    assertThatThrownBy(() -> OidcSettings.secureUri(uri)).isInstanceOf(IllegalStateException.class);
  }

  @Test void publicExemptionsAreOnlyThreeExactGetRoutes() {
    for (String path : List.of("config", "start", "callback")) {
      String route = "/api/v1/auth/oidc/" + path;
      assertThat(OidcController.isPublicRequest("GET", route)).isTrue();
      assertThat(OidcController.isPublicRequest("POST", route)).isFalse();
      assertThat(OidcController.isPublicRequest("GET", route + "/extra")).isFalse();
    }
    assertThat(OidcController.isPublicRequest("GET", "/api/auth/me")).isFalse();
  }

  private MockEnvironment configured() {
    return new MockEnvironment().withProperty("TEST_ISSUER", ISSUER).withProperty("TEST_CLIENT_ID", CLIENT)
        .withProperty("TEST_CLIENT_SECRET", SECRET).withProperty("TEST_CALLBACK_URL", CALLBACK.toString()).withProperty("TEST_OWNER_SUBJECT", OWNER);
  }
  private static void assertStatus(Runnable action, int status) {
    assertThatThrownBy(action::run).isInstanceOfSatisfying(OidcFlow.Failure.class, failure -> assertThat(failure.status).isEqualTo(status));
  }

  static final class TestClock extends Clock {
    Instant now = Instant.now();
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return this; }
    @Override public Instant instant() { return now; }
  }

  static final class Fixture implements OidcTransport {
    final RSAKey key;
    final TestClock clock = new TestClock();
    AuthenticationRequest auth;
    String failure = "";
    int tokenCalls;
    int metadataCalls;
    Fixture() throws Exception { key = new RSAKeyGenerator(2048).keyID("test-key").generate(); }
    OidcFlow.Start start(OidcFlow flow) throws Exception {
      var start = flow.start();
      auth = AuthenticationRequest.parse(start.location());
      return start;
    }
    @Override public HTTPResponse send(HTTPRequest request) throws java.io.IOException {
      try {
        String path = request.getURL().getPath();
        if (path.endsWith("/.well-known/openid-configuration")) {
          metadataCalls++;
          if ("metadata-unavailable".equals(failure)) throw new java.io.IOException("test outage");
          return json(200, Map.of(
              "issuer", "metadata-issuer".equals(failure) ? "https://other.example/" : ISSUER,
              "authorization_endpoint", "https://idp.example/authorize/",
              "token_endpoint", "external-token".equals(failure) ? "https://other.example/token/" : "https://idp.example/token/",
              "jwks_uri", "https://idp.example/keys/",
              "response_types_supported", List.of("code"),
              "subject_types_supported", List.of("public"),
              "id_token_signing_alg_values_supported", List.of("RS256"),
              "code_challenge_methods_supported", List.of("missing-pkce".equals(failure) ? "plain" : "S256")));
        }
        if (path.equals("/keys/")) return "keys-unavailable".equals(failure) ? json(503, Map.of()) : json(200, new JWKSet(key.toPublicJWK()).toJSONObject());
        if (!path.equals("/token/")) throw new java.io.IOException("Unexpected test endpoint");
        tokenCalls++;
        if ("token-unavailable".equals(failure)) return json(503, Map.of());
        var grant = (AuthorizationCodeGrant) TokenRequest.parse(request).getAuthorizationGrant();
        assertThat(grant.getRedirectionURI()).isEqualTo(CALLBACK);
        assertThat(CodeChallenge.compute(CodeChallengeMethod.S256, grant.getCodeVerifier())).isEqualTo(auth.getCodeChallenge());
        var claims = new JWTClaimsSet.Builder().issuer(ISSUER).subject(OWNER).audience(CLIENT)
            .expirationTime(Date.from(Instant.now().plusSeconds(300))).issueTime(new Date())
            .claim("nonce", auth.getNonce().getValue());
        switch (failure) {
          case "issuer" -> claims.issuer("https://other.example/");
          case "audience" -> claims.audience("other-client");
          case "azp" -> claims.claim("azp", "other-client");
          case "multi-audience" -> claims.audience(List.of(CLIENT, "other-client"));
          case "subject" -> claims.subject("non-owner");
          case "nonce" -> claims.claim("nonce", "other-nonce");
          case "expired" -> claims.expirationTime(Date.from(Instant.now().minusSeconds(100)));
          case "future-iat" -> claims.issueTime(Date.from(Instant.now().plusSeconds(100)));
          case "old-iat" -> claims.issueTime(Date.from(Instant.now().minusSeconds(700)));
          case "future-nbf" -> claims.notBeforeTime(Date.from(Instant.now().plusSeconds(100)));
        }
        JWSAlgorithm algorithm = "algorithm".equals(failure) ? JWSAlgorithm.RS512 : JWSAlgorithm.RS256;
        var jwt = new SignedJWT(new JWSHeader.Builder(algorithm).keyID("test-key").build(), claims.build());
        var signer = "signature".equals(failure) ? new RSAKeyGenerator(2048).generate() : key;
        jwt.sign(new RSASSASigner(signer));
        var body = new HashMap<String, Object>();
        body.put("access_token", "synthetic-unused-access-token");
        body.put("token_type", "Bearer");
        if (!"missing-id-token".equals(failure)) body.put("id_token", jwt.serialize());
        return json(200, body);
      } catch (java.io.IOException e) { throw e; }
        catch (Exception e) { throw new java.io.IOException("Test fixture failed", e); }
    }
    private HTTPResponse json(int status, Map<String, ?> body) {
      var response = new HTTPResponse(status);
      response.setHeader("Content-Type", "application/json");
      response.setContent(net.minidev.json.JSONValue.toJSONString(body));
      return response;
    }
  }
}
