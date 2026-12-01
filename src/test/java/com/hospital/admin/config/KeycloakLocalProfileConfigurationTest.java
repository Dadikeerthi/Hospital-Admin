package com.hospital.admin.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeycloakLocalProfileConfigurationTest {

    @Test
    void defaultsToLocalHospitalAdminKeycloakConfiguration() throws IOException {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        MutablePropertySources propertySources = new MutablePropertySources();
        propertySources.addFirst(loader.load("application-local", new ClassPathResource("application-local.yml")).get(0));
        propertySources.addLast(loader.load("application", new ClassPathResource("application.yml")).get(0));
        PropertySourcesPropertyResolver resolver = new PropertySourcesPropertyResolver(propertySources);

        assertEquals("http://localhost:8089", resolver.getProperty("keycloak.server-url"));
        assertEquals("activelife-test", resolver.getProperty("keycloak.realm"));
        assertEquals("hospital-admin", resolver.getProperty("keycloak.client-id"));
        assertEquals("", resolver.getProperty("keycloak.client-secret"));
        assertEquals("admin-cli", resolver.getProperty("keycloak.admin.client-id"));
        assertEquals("", resolver.getProperty("keycloak.admin.username"));
        assertEquals("", resolver.getProperty("keycloak.admin.password"));
        assertEquals("false", resolver.getProperty("keycloak.ssl.use-uat-certificate"));
        assertEquals("http://localhost:8089/realms/activelife-test/protocol/openid-connect/certs",
                resolver.getProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri"));
    }

    @Test
    void allowsKeycloakServerUrlEnvironmentOverride() throws IOException {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        MutablePropertySources propertySources = new MutablePropertySources();
        propertySources.addFirst(new MapPropertySource("testEnvironment", Map.of(
                "KEYCLOAK_SERVER_URL", "https://keycloak-override.example:9443")));
        propertySources.addLast(loader.load("application-local", new ClassPathResource("application-local.yml")).get(0));
        propertySources.addLast(loader.load("application", new ClassPathResource("application.yml")).get(0));
        PropertySourcesPropertyResolver resolver = new PropertySourcesPropertyResolver(propertySources);

        assertEquals("https://keycloak-override.example:9443", resolver.getProperty("keycloak.server-url"));
        assertEquals("https://keycloak-override.example:9443/realms/activelife-test/protocol/openid-connect/certs",
                resolver.getProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri"));
    }

    @Test
    void safeServerUrlOmitsCredentialsAndOtherSensitiveUrlComponents() {
        String safeUrl = KeycloakProperties.safeServerUrl(
                "https://admin:secret@keycloak.example:9443/path?access_token=secret#fragment");

        assertEquals("https://keycloak.example:9443", safeUrl);
    }

    @Test
    void resolvesKeycloakCredentialsFromEnvironment() throws IOException {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        MutablePropertySources propertySources = new MutablePropertySources();
        propertySources.addFirst(new MapPropertySource("testEnvironment", Map.of(
                "KEYCLOAK_ADMIN_USERNAME", "test-admin",
                "KEYCLOAK_ADMIN_PASSWORD", "test-password",
                "KEYCLOAK_ADMIN_CLIENT_ID", "test-admin-client")));
        propertySources.addLast(loader.load("application-local", new ClassPathResource("application-local.yml")).get(0));
        propertySources.addLast(loader.load("application", new ClassPathResource("application.yml")).get(0));
        PropertySourcesPropertyResolver resolver = new PropertySourcesPropertyResolver(propertySources);

        assertEquals("test-admin", resolver.getProperty("keycloak.admin.username"));
        assertEquals("test-password", resolver.getProperty("keycloak.admin.password"));
        assertEquals("test-admin-client", resolver.getProperty("keycloak.admin.client-id"));
        assertEquals("", resolver.getProperty("keycloak.client-secret"));
    }
}