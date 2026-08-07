package com.familyos.shared.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "familyos.security")
public class SecurityProperties {

    private final Cors cors = new Cors();

    public Cors getCors() {
        return cors;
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
