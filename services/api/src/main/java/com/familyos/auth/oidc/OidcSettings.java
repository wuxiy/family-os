package com.familyos.auth.oidc;

import java.net.URI;
import org.springframework.core.env.Environment;

record OidcSettings(URI issuer, String clientId, String clientSecret, URI callback,
                    String ownerSubject, String caFile, boolean loopback, String cookieName) {
  static OidcSettings load(Environment env, String prefix, String cookieName) {
    String[] names = {"ISSUER", "CLIENT_ID", "CLIENT_SECRET", "CALLBACK_URL", "OWNER_SUBJECT"};
    String[] values = java.util.Arrays.stream(names).map(n -> env.getProperty(prefix + n, "").trim()).toArray(String[]::new);
    long present = java.util.Arrays.stream(values).filter(v -> !v.isEmpty()).count();
    String ca = env.getProperty(prefix + "CA_FILE", "").trim();
    boolean loopback = env.getProperty(prefix + "LOOPBACK", Boolean.class, false);
    if (present == 0 && ca.isEmpty() && !loopback) return new OidcSettings(null, "", "", null, "", "", false, cookieName);
    if (present != names.length) throw new IllegalStateException("Incomplete OIDC configuration");
    URI issuer = secureUri(values[0]);
    URI callback = secureUri(values[3]);
    if (!issuer.getPath().endsWith("/") || !"/api/v1/auth/oidc/callback".equals(callback.getPath()))
      throw new IllegalStateException("Invalid OIDC endpoint configuration");
    if (!env.getProperty("sa-token.cookie.secure", Boolean.class, false)
        || !env.getProperty("sa-token.cookie.http-only", Boolean.class, true)
        || !env.getProperty("sa-token.cookie.domain", "").isBlank())
      throw new IllegalStateException("OIDC requires secure host-only HttpOnly sessions");
    if (loopback && ca.isEmpty()) throw new IllegalStateException("OIDC loopback requires a private CA");
    return new OidcSettings(issuer, values[1], values[2], callback, values[4], ca, loopback, cookieName);
  }

  static URI secureUri(String value) {
    try {
      URI uri = URI.create(value);
      if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
          || (uri.getPort() != -1 && uri.getPort() != 443) || uri.getQuery() != null || uri.getFragment() != null)
        throw new IllegalArgumentException();
      return uri;
    } catch (RuntimeException e) { throw new IllegalStateException("OIDC requires a fixed HTTPS endpoint"); }
  }

  boolean enabled() { return issuer != null; }
  void checkOrigin(URI uri) {
    secureUri(uri.toString());
    if (!issuer.getHost().equals(uri.getHost())) throw new IllegalStateException("Untrusted OIDC endpoint");
  }
  @Override public String toString() { return "OidcSettings[enabled=" + enabled() + "]"; }
}
