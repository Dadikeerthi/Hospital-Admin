package com.hospital.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Login request – admin provides phone or email plus password.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {

    /**
     * Phone number OR email address. The service will detect which one is provided.
     */
    @NotBlank(message = "Phone or email is required")
    private String identifier;

    @NotBlank(message = "Password is required")
    private String password;
}
