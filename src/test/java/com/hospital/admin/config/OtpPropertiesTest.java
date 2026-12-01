package com.hospital.admin.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OtpPropertiesTest {

    @Test
    void permitsFixedOtpOnlyWithLocalProfileAndSixDigitValue() {
        OtpProperties properties = new OtpProperties(environmentWithProfiles("local"));
        properties.setUseFixed(true);
        properties.setFixedCode("123456");

        assertDoesNotThrow(properties::validate);
    }

    @Test
    void rejectsFixedOtpOutsideLocalProfile() {
        OtpProperties properties = new OtpProperties(environmentWithProfiles("prod"));
        properties.setUseFixed(true);
        properties.setFixedCode("123456");

        assertThrows(IllegalStateException.class, properties::validate);
    }

    @Test
    void rejectsFixedOtpWhenLocalAndNonLocalProfilesAreCombined() {
        OtpProperties properties = new OtpProperties(environmentWithProfiles("local", "prod"));
        properties.setUseFixed(true);
        properties.setFixedCode("123456");

        assertThrows(IllegalStateException.class, properties::validate);
    }

    @Test
    void rejectsInvalidOtpExpiryAndAttemptConfiguration() {
        OtpProperties properties = new OtpProperties(environmentWithProfiles("prod"));
        properties.setExpiryMinutes(0);
        assertThrows(IllegalStateException.class, properties::validate);

        properties.setExpiryMinutes(10);
        properties.setMaxAttempts(0);
        assertThrows(IllegalStateException.class, properties::validate);
    }

    @Test
    void bindsOtpPropertiesFromApplicationConfiguration() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
                .withUserConfiguration(OtpProperties.class)
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("local"))
                .withPropertyValues(
                        "app.otp.use-fixed=true",
                        "app.otp.fixed-code=123456",
                        "app.otp.expiry-minutes=8",
                        "app.otp.max-attempts=4")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    OtpProperties properties = context.getBean(OtpProperties.class);
                    assertThat(properties.isUseFixed()).isTrue();
                    assertThat(properties.getFixedCode()).isEqualTo("123456");
                    assertThat(properties.getExpiryMinutes()).isEqualTo(8);
                    assertThat(properties.getMaxAttempts()).isEqualTo(4);
                });
    }

    private MockEnvironment environmentWithProfiles(String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        return environment;
    }
}