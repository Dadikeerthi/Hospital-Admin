package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.time.LocalDate;

/**
 * JPA entity for the {@code hospital_license} table.
 */
@Entity
@Table(name = "hospital_license")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalLicense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Hospital hospital;

    @Column(name = "license_number", length = 50, nullable = false, unique = true)
    private String licenseNumber;

    @Column(name = "is_current", nullable = false)
    private Boolean isCurrent;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_to", nullable = false)
    private LocalDate validTo;

    @Column(name = "document_path", length = 500, nullable = false)
    private String documentPath;

    // Read‑only generated column (virtual)
    @Column(name = "current_license_hospital_id", insertable = false, updatable = false)
    private Long currentLicenseHospitalId;
}
