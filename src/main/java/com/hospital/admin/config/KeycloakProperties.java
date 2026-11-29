package com.hospital.admin.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.net.URI;

/**
 * Binds {@code keycloak.*} properties from {@code application.yml}.
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "keycloak")
@Slf4j
public class KeycloakProperties {

    private String serverUrl;
    private String realm;
    private String clientId;
    private String clientSecret;
    private Admin admin = new Admin();

    @PostConstruct
    void logResolvedServerUrl() {
        log.info("Keycloak server URL resolved to {}", safeServerUrl(serverUrl));
    }

    static String safeServerUrl(String serverUrl) {
        if (serverUrl == null || serverUrl.isBlank()) {
            return "<not configured>";
        }

        try {
            URI uri = URI.create(serverUrl);
            String host = uri.getHost();
            if (!uri.isAbsolute() || host == null) {
                return "<invalid URL omitted>";
            }
            if (host.contains(":") && !host.startsWith("[")) {
                host = "[" + host + "]";
            }
            return uri.getScheme() + "://" + host + (uri.getPort() < 0 ? "" : ":" + uri.getPort());
        } catch (IllegalArgumentException e) {
            return "<invalid URL omitted>";
        }
    }

    @Data
    public static class Admin {
        private String username;
        private String password;
        private String clientId;
    }
}
