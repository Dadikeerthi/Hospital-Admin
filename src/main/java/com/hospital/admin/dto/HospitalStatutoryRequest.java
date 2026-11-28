package com.hospital.admin.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for optional statutory information.
 * All fields are optional but validated if present.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalStatutoryRequest {

    @Size(max = 15, message = "GSTIN must be at most 15 characters")
    private String gstin;

    @Size(max = 10, message = "PAN must be at most 10 characters")
    private String pan;

    @Size(max = 100, message = "Bank account holder must be at most 100 characters")
    private String bankAccountHolder;

    @Size(max = 30, message = "Bank account number must be at most 30 characters")
    private String bankAccountNumber;

    @Size(max = 11, message = "IFSC must be at most 11 characters")
    private String ifsc;
}
