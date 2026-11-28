package com.hospital.admin.config;

import com.hospital.admin.security.LicenseExpiryInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers {@link LicenseExpiryInterceptor} for all operational HospitalAdmin endpoints,
 * excluding auth, registration, hospital types, health, Swagger, summary, and license renewal.
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final LicenseExpiryInterceptor licenseExpiryInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(licenseExpiryInterceptor)
                .addPathPatterns("/api/v1/hospital-admin/**")
                .excludePathPatterns(
                        "/api/v1/hospital-admin/health",
                        "/api/v1/hospital-admin/auth/**",
                        "/api/v1/hospital-admin/registrations/**",
                        "/api/v1/hospital-admin/hospital-types/**",
                        "/api/v1/hospital-admin/hospitals/summary",
                        "/api/v1/hospital-admin/hospitals/license/renew"
                );
    }
}
