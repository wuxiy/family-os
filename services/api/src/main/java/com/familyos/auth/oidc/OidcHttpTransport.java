package com.familyos.auth.oidc;

import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.ClientTlsStrategyBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.support.ClassicRequestBuilder;
import org.apache.hc.core5.ssl.SSLContexts;
import org.apache.hc.core5.util.Timeout;

final class OidcHttpTransport implements OidcTransport, AutoCloseable {
  private final OidcSettings settings;
  private final CloseableHttpClient client;

  OidcHttpTransport(OidcSettings settings) {
    this.settings = settings;
    try {
      var ssl = SSLContexts.custom();
      if (!settings.caFile().isEmpty()) {
        KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
        trust.load(null, null);
        try (var input = Files.newInputStream(Path.of(settings.caFile()))) {
          var certs = CertificateFactory.getInstance("X.509").generateCertificates(input);
          if (certs.isEmpty()) throw new IllegalStateException();
          int index = 0;
          for (var cert : certs) trust.setCertificateEntry("oidc-ca-" + index++, cert);
        }
        ssl.loadTrustMaterial(trust, null);
      }
      // Only this client's dial address changes; Host, SNI and hostname verification stay intact.
      var dns = new SystemDefaultDnsResolver() {
        @Override public String resolveCanonicalHostname(String host) throws java.net.UnknownHostException {
          if (!settings.issuer().getHost().equals(host)) throw new java.net.UnknownHostException("Untrusted OIDC host");
          return settings.loopback() ? host : super.resolveCanonicalHostname(host);
        }
        @Override public InetAddress[] resolve(String host) throws java.net.UnknownHostException {
          if (!settings.issuer().getHost().equals(host)) throw new java.net.UnknownHostException("Untrusted OIDC host");
          return settings.loopback() ? new InetAddress[]{InetAddress.getByAddress(new byte[]{127, 0, 0, 1})} : super.resolve(host);
        }
      };
      var manager = PoolingHttpClientConnectionManagerBuilder.create()
          .setDnsResolver(dns)
          .setTlsSocketStrategy(ClientTlsStrategyBuilder.create().setSslContext(ssl.build()).buildClassic())
          .setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(3))
              .setSocketTimeout(Timeout.ofSeconds(5)).build())
          .setMaxConnTotal(8).setMaxConnPerRoute(8).build();
      client = HttpClients.custom().setConnectionManager(manager)
          .setDefaultRequestConfig(RequestConfig.custom().setConnectionRequestTimeout(Timeout.ofSeconds(2))
              .setResponseTimeout(Timeout.ofSeconds(5)).build())
          .disableRedirectHandling().disableAutomaticRetries().disableCookieManagement().build();
    } catch (Exception e) { throw new IllegalStateException("Invalid OIDC TLS configuration"); }
  }

  @Override public HTTPResponse send(HTTPRequest request) throws IOException {
    try {
      var uri = request.getURL().toURI();
      settings.checkOrigin(uri);
      var builder = ClassicRequestBuilder.create(request.getMethod().name()).setUri(uri);
      request.getHeaderMap().forEach((name, values) -> values.forEach(value -> builder.addHeader(name, value)));
      if (request.getBody() != null)
        builder.setEntity(request.getBody(), ContentType.APPLICATION_FORM_URLENCODED);
      return client.execute(builder.build(), response -> {
        if (response.getCode() >= 300 && response.getCode() < 400) throw new IOException("OIDC redirect rejected");
        HTTPResponse result = new HTTPResponse(response.getCode());
        if (response.getEntity() != null) {
          try (var input = response.getEntity().getContent()) {
            byte[] data = input.readNBytes(1_048_577);
            if (data.length > 1_048_576) throw new IOException("OIDC response too large");
            result.setContent(new String(data, StandardCharsets.UTF_8));
          }
        }
        result.setHeader("Content-Type", "application/json");
        return result;
      });
    } catch (IOException e) { throw e; }
      catch (Exception e) { throw new IOException("OIDC transport failed"); }
  }

  @Override public void close() throws IOException { client.close(); }
}
