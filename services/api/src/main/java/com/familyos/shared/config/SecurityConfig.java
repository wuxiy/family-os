package com.familyos.shared.config;

import com.familyos.auth.SessionToken;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationProvider;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.security.web.authentication.preauth.RequestHeaderAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, SessionToken sessionToken) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authException) -> writeUnauthorized(res))
                        .accessDeniedHandler((req, res, accessDeniedException) -> writeUnauthorized(res)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**", "/actuator/health").permitAll()
                        .anyRequest().authenticated())
                .addFilterAt(tokenAuthFilter(sessionToken.value()), RequestHeaderAuthenticationFilter.class)
                .authenticationProvider(preAuth());
        return http.build();
    }

    @Bean
    public PreAuthenticatedAuthenticationProvider preAuth() {
        PreAuthenticatedAuthenticationProvider provider = new PreAuthenticatedAuthenticationProvider();
        provider.setPreAuthenticatedUserDetailsService(token ->
                new User("owner", "", List.of()));
        return provider;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:3000", "http://127.0.0.1:3000"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    static void writeUnauthorized(HttpServletResponse res) throws IOException {
        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"code\":\"UNAUTHORIZED\",\"message\":\"需要先登录\",\"retryable\":false}");
    }

    private RequestHeaderAuthenticationFilter tokenAuthFilter(String expectedToken) {
        RequestHeaderAuthenticationFilter filter = new RequestHeaderAuthenticationFilter() {
            @Override
            protected Object getPreAuthenticatedPrincipal(HttpServletRequest req) {
                if (req.getCookies() == null) {
                    return null;
                }
                for (Cookie cookie : req.getCookies()) {
                    if ("familyos_token".equals(cookie.getName()) && expectedToken.equals(cookie.getValue())) {
                        return "owner";
                    }
                }
                return null;
            }

            @Override
            protected Object getPreAuthenticatedCredentials(HttpServletRequest req) {
                return "N/A";
            }
        };
        filter.setAuthenticationManager(auth -> new PreAuthenticatedAuthenticationToken(
                auth.getPrincipal(), auth.getCredentials(), List.of()));
        return filter;
    }
}
