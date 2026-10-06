package com.familyos.auth.oidc;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.oauth2.sdk.AuthorizationCode;
import com.nimbusds.oauth2.sdk.AuthorizationCodeGrant;
import com.nimbusds.oauth2.sdk.ResponseType;
import com.nimbusds.oauth2.sdk.Scope;
import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.auth.ClientSecretBasic;
import com.nimbusds.oauth2.sdk.auth.Secret;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.id.ClientID;
import com.nimbusds.oauth2.sdk.id.Issuer;
import com.nimbusds.oauth2.sdk.id.State;
import com.nimbusds.oauth2.sdk.pkce.CodeChallengeMethod;
import com.nimbusds.oauth2.sdk.pkce.CodeVerifier;
import com.nimbusds.openid.connect.sdk.AuthenticationRequest;
import com.nimbusds.openid.connect.sdk.Nonce;
import com.nimbusds.openid.connect.sdk.OIDCTokenResponseParser;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import com.nimbusds.openid.connect.sdk.validators.IDTokenValidator;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

final class OidcFlow implements AutoCloseable {
  static final int MAX_PENDING = 128;
  static final Duration LIFETIME = Duration.ofMinutes(10);
  private final OidcSettings settings;
  private final OidcTransport transport;
  private final Clock clock;
  private final Map<String, Pending> pending = new HashMap<>();
  private OIDCProviderMetadata metadata;
  private Instant metadataExpiry = Instant.MIN;
  private Instant retryAfter = Instant.MIN;

  OidcFlow(OidcSettings settings) {
    this(settings, settings.enabled() ? new OidcHttpTransport(settings) : null, Clock.systemUTC());
  }
  OidcFlow(OidcSettings settings, OidcTransport transport, Clock clock) {
    this.settings = settings; this.transport = transport; this.clock = clock;
  }

  synchronized Start start() {
    requireEnabled();
    var provider = provider();
    Instant now = clock.instant();
    pending.values().removeIf(value -> !value.expires().isAfter(now));
    if (pending.size() >= MAX_PENDING) throw new Failure(503);
    State state = new State();
    Nonce nonce = new Nonce();
    CodeVerifier verifier = new CodeVerifier();
    String binding = new State().getValue();
    var auth = new AuthenticationRequest.Builder(ResponseType.CODE, new Scope("openid"), new ClientID(settings.clientId()), settings.callback())
        .endpointURI(provider.getAuthorizationEndpointURI()).state(state).nonce(nonce)
        .codeChallenge(verifier, CodeChallengeMethod.S256).build();
    pending.put(state.getValue(), new Pending(binding, nonce, verifier, now.plus(LIFETIME)));
    return new Start(auth.toURI(), binding);
  }

  void complete(String state, String binding, String code, String error) {
    requireEnabled();
    Pending transaction;
    synchronized (this) { transaction = state == null ? null : pending.remove(state); }
    if (transaction == null || !transaction.expires().isAfter(clock.instant()) || binding == null
        || !MessageDigest.isEqual(transaction.binding().getBytes(StandardCharsets.UTF_8), binding.getBytes(StandardCharsets.UTF_8))
        || error != null || code == null || code.isBlank() || code.length() > 4096) throw new Failure(403);
    var provider = provider();
    try {
      var request = new TokenRequest(provider.getTokenEndpointURI(),
          new ClientSecretBasic(new ClientID(settings.clientId()), new Secret(settings.clientSecret())),
          new AuthorizationCodeGrant(new AuthorizationCode(code), settings.callback(), transaction.verifier()));
      var response = transport.send(request.toHTTPRequest());
      if (response.getStatusCode() >= 500) throw new Failure(503);
      var tokens = OIDCTokenResponseParser.parse(response);
      if (!tokens.indicatesSuccess()) throw new Failure(403);
      if (!(tokens instanceof com.nimbusds.openid.connect.sdk.OIDCTokenResponse oidcTokens)) throw new Failure(403);
      var jwt = oidcTokens.getOIDCTokens().getIDToken();
      if (jwt == null) throw new Failure(403);
      var keysResponse = transport.send(new HTTPRequest(HTTPRequest.Method.GET, provider.getJWKSetURI().toURL()));
      if (keysResponse.getStatusCode() != 200) throw new Failure(503);
      var validator = new IDTokenValidator(new Issuer(settings.issuer().toString()), new ClientID(settings.clientId()),
          JWSAlgorithm.RS256, JWKSet.parse(keysResponse.getContent()));
      validator.setMaxClockSkew(30);
      var claims = validator.validate(jwt, transaction.nonce());
      var raw = jwt.getJWTClaimsSet();
      String azp = raw.getStringClaim("azp");
      if (!settings.ownerSubject().equals(claims.getSubject().getValue())
          || (azp != null && !settings.clientId().equals(azp))
          || (raw.getAudience().size() > 1 && azp == null)
          || raw.getIssueTime() == null || raw.getIssueTime().toInstant().isBefore(clock.instant().minus(LIFETIME))
          || (raw.getNotBeforeTime() != null && raw.getNotBeforeTime().toInstant().isAfter(clock.instant().plusSeconds(30)))
          || raw.getIssueTime().toInstant().isAfter(clock.instant().plusSeconds(30))) throw new Failure(403);
    } catch (Failure e) { throw e; }
      catch (java.io.IOException e) { throw new Failure(503); }
      catch (Exception e) { throw new Failure(403); }
  }

  private synchronized OIDCProviderMetadata provider() {
    Instant now = clock.instant();
    if (metadata != null && metadataExpiry.isAfter(now)) return metadata;
    if (retryAfter.isAfter(now)) throw new Failure(503);
    try {
      var url = OIDCProviderMetadata.resolveURL(new Issuer(settings.issuer().toString()));
      var response = transport.send(new HTTPRequest(HTTPRequest.Method.GET, url));
      if (response.getStatusCode() != 200) throw new Failure(503);
      var found = OIDCProviderMetadata.parse(response.getContent());
      if (!settings.issuer().toString().equals(found.getIssuer().getValue())
          || found.getIDTokenJWSAlgs() == null || !found.getIDTokenJWSAlgs().contains(JWSAlgorithm.RS256)
          || found.getCodeChallengeMethods() == null || !found.getCodeChallengeMethods().contains(CodeChallengeMethod.S256))
        throw new Failure(503);
      settings.checkOrigin(found.getAuthorizationEndpointURI());
      settings.checkOrigin(found.getTokenEndpointURI());
      settings.checkOrigin(found.getJWKSetURI());
      metadata = found; metadataExpiry = now.plusSeconds(300);
      return metadata;
    } catch (Exception e) {
      retryAfter = now.plusSeconds(5);
      throw new Failure(503);
    }
  }

  private void requireEnabled() { if (!settings.enabled()) throw new Failure(404); }
  @Override public void close() throws Exception { if (transport instanceof AutoCloseable closeable) closeable.close(); }
  record Start(URI location, String binding) {}
  private record Pending(String binding, Nonce nonce, CodeVerifier verifier, Instant expires) {}
  static final class Failure extends RuntimeException {
    final int status;
    Failure(int status) { super("Unified sign-in unavailable", null, false, false); this.status = status; }
  }
}
