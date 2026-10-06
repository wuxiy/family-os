package com.familyos.auth.oidc;

import cn.dev33.satoken.stp.StpUtil;

import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OidcController {
  private static final Set<String> PUBLIC_PATHS = Set.of("/api/v1/auth/oidc/config", "/api/v1/auth/oidc/start", "/api/v1/auth/oidc/callback");
  private final OidcSettings settings;
  private final OidcFlow flow;

  @org.springframework.beans.factory.annotation.Autowired
  public OidcController(Environment environment) {
    this(OidcSettings.load(environment, "FAMILYOS_OIDC_", "__Host-familyos-oidc"));
  }

  private OidcController(OidcSettings settings) {
    this(settings, new OidcFlow(settings));
  }

  OidcController(OidcSettings settings, OidcFlow flow) {
    this.settings = settings;
    this.flow = flow;
  }

  public static boolean isPublicRequest(String method, String path) {
    return "GET".equals(method) && PUBLIC_PATHS.contains(path);
  }

  @GetMapping("/api/v1/auth/oidc/config")
  public Map<String, Boolean> config(HttpServletResponse response) {
    privateHeaders(response);
    return Map.of("enabled", settings.enabled());
  }

  @GetMapping("/api/v1/auth/oidc/start")
  public void start(HttpServletResponse response) throws IOException {
    privateHeaders(response);
    try {
      var start = flow.start();
      cookie(response, start.binding(), OidcFlow.LIFETIME.getSeconds());
      response.sendRedirect(start.location().toString());
    } catch (OidcFlow.Failure failure) { fail(response, failure.status); }
  }

  @org.springframework.web.bind.annotation.RequestMapping(
      path = {"/api/v1/auth/oidc/config", "/api/v1/auth/oidc/start", "/api/v1/auth/oidc/callback"},
      method = {org.springframework.web.bind.annotation.RequestMethod.POST, org.springframework.web.bind.annotation.RequestMethod.PUT,
          org.springframework.web.bind.annotation.RequestMethod.PATCH, org.springframework.web.bind.annotation.RequestMethod.DELETE,
          org.springframework.web.bind.annotation.RequestMethod.HEAD})
  public void unsupportedMethod(HttpServletResponse response) {
    privateHeaders(response);
    response.setStatus(405);
  }

  @GetMapping("/api/v1/auth/oidc/callback")
  public void callback(HttpServletRequest request, HttpServletResponse response) throws IOException {
    privateHeaders(response);
    cookie(response, "", 0);
    try {
      flow.complete(parameter(request, "state"), binding(request), parameter(request, "code"), parameter(request, "error"));
      StpUtil.login("owner");
      response.sendRedirect("/");
    } catch (OidcFlow.Failure failure) { fail(response, failure.status); }
      catch (Exception failure) { fail(response, 503); }
  }

  private String binding(HttpServletRequest request) {
    String found = null;
    if (request.getCookies() != null) for (Cookie cookie : request.getCookies()) {
      if (settings.cookieName().equals(cookie.getName())) {
        if (found != null) throw new OidcFlow.Failure(403);
        found = cookie.getValue();
      }
    }
    return found;
  }
  private static String parameter(HttpServletRequest request, String name) {
    var values = request.getParameterValues(name);
    if (values == null) return null;
    if (values.length != 1 || values[0].length() > 4096) throw new OidcFlow.Failure(403);
    return values[0];
  }
  private void cookie(HttpServletResponse response, String value, long maxAge) {
    response.addHeader("Set-Cookie", ResponseCookie.from(settings.cookieName(), value).path("/")
        .secure(true).httpOnly(true).sameSite("Lax").maxAge(maxAge).build().toString());
  }
  private static void privateHeaders(HttpServletResponse response) {
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("Referrer-Policy", "no-referrer");
  }
  private static void fail(HttpServletResponse response, int status) throws IOException {
    response.setStatus(status);
    response.setContentType("text/plain;charset=UTF-8");
    response.getWriter().write(status == 403 ? "统一身份未获准，请返回登录页。" : "统一登录暂不可用，请返回登录页使用原登录方式。");
  }
  @PreDestroy public void close() throws Exception { flow.close(); }
}
