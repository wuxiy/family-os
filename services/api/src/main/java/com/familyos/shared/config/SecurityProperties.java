package com.familyos.shared.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "familyos.security")
public class SecurityProperties {

    private final Cors cors = new Cors();

    /**
     * 反向代理地址（精确 IP 或 IPv4 CIDR，逗号分隔）。只有来自这些地址的
     * 请求才解析 X-Forwarded-For（CEND-AUD-006）；默认为空 = 不信任任何
     * 代理，直连时伪造 header 不能绕过按 IP 的失败限流。
     */
    private List<String> trustedProxies = new ArrayList<>();

    public Cors getCors() {
        return cors;
    }

    public List<String> getTrustedProxies() {
        return trustedProxies;
    }

    public void setTrustedProxies(List<String> trustedProxies) {
        this.trustedProxies = trustedProxies;
    }

    public static class Cors {

        /**
         * Origins allowed to call the API with credentials. Defaults cover
         * local development; production deployments must override via
         * FAMILYOS_CORS_ALLOWED_ORIGINS (comma-separated).
         */
        private List<String> allowedOrigins =
                new ArrayList<>(List.of("http://localhost:3000", "http://127.0.0.1:3000"));

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }
}
