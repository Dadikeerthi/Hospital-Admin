package com.hospital.admin.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeycloakHttpClientLiveIntegrationTest {

    @Test
    @EnabledIfEnvironmentVariable(named = "KEYCLOAK_SSL_LIVE_TEST", matches = "true")
    void connectsToUatAndAcquiresAdminTokenWithoutExposingIt() throws Exception {
        PropertySource<?> application = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml")).get(0);
        String serverUrl = (String) application.getProperty("keycloak.server-url");
        String username = property(application, "KEYCLOAK_ADMIN_USERNAME", "keycloak.admin.username");
        String password = property(application, "KEYCLOAK_ADMIN_PASSWORD", "keycloak.admin.password");
        String clientId = property(application, "KEYCLOAK_ADMIN_CLIENT_ID", "keycloak.admin.client-id");

        RestClient restClient = KeycloakHttpClientConfiguration.createRestClient(true,
                new ClassPathResource("certificates/keycloak-server.crt"));

        restClient.get()
                .uri(serverUrl + "/realms/master/.well-known/openid-configuration")
                .retrieve()
                .toBodilessEntity();

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", clientId);
        form.add("username", username);
        form.add("password", password);
        Map<String, Object> response = restClient.post()
                .uri(serverUrl + "/realms/master/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });

        assertNotNull(response);
        assertTrue(response.containsKey("access_token"));
    }

    private static String property(PropertySource<?> properties, String environmentVariable, String propertyName) {
        String value = System.getenv(environmentVariable);
        return value != null && !value.isBlank() ? value : (String) properties.getProperty(propertyName);
    }
}