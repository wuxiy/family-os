package com.familyos.shared.config;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.filter.SaServletFilter;
import cn.dev33.satoken.stp.StpUtil;
import com.familyos.auth.oidc.OidcController;
import com.familyos.auth.invite.InviteProperties;
import com.familyos.wechat.CEndProperties;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@Configuration
@EnableConfigurationProperties({SecurityProperties.class, CEndProperties.class, InviteProperties.class})
public class SaTokenSecurityConfig {

    static final String UNAUTHORIZED_JSON =
            "{\"code\":\"UNAUTHORIZED\",\"message\":\"需要先登录\",\"retryable\":false}";

    @Bean
    public SaServletFilter saServletFilter(CEndProperties cEndProperties) {
        List<String> excludes = new ArrayList<>(List.of("/api/v1/auth/login", "/actuator/health"));
        if (cEndProperties.isEnabled()) {
            // 只精确放行两个 C 端公开端点；/me 与 /logout 仍要求登录。
            excludes.add("/api/v1/c/auth/wechat-login");
            excludes.add("/api/v1/c/auth/join");
        }
        return new SaServletFilter()
                .addInclude("/**")
                .addExclude(excludes.toArray(new String[0]))
                .setAuth(obj -> {
                    var request = SaHolder.getRequest();
                    if (!("GET".equals(request.getMethod()) && "/api/integrations/locus/v1/pending-tasks".equals(request.getRequestPath()))
                            && !OidcController.isPublicRequest(request.getMethod(), request.getRequestPath())) {
                        StpUtil.checkLogin();
                    }
                })
                .setError(e -> {
                    SaHolder.getResponse()
                            .setStatus(401)
                            .setHeader("Content-Type", "application/json;charset=UTF-8");
                    return UNAUTHORIZED_JSON;
                });
    }

    /**
     * CORS must run before the auth filter so preflight OPTIONS requests are
     * answered without a session.
     */
    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilter(SecurityProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.getCors().getAllowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);

        FilterRegistrationBean<CorsFilter> bean = new FilterRegistrationBean<>(new CorsFilter(source));
        bean.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return bean;
    }
}
