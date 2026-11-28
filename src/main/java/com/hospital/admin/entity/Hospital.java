package com.hospital.admin.entity;

import com.hospital.admin.enums.HospitalAccessRestriction;
import com.hospital.admin.enums.HospitalOperationalStatus;
import jakarta.persistence.*;
import com.hospital.admin.converter.YearAttributeConverter;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * JPA entity representing the {@code hospital} table.
 * Mirrors the coding conventions of HealthApp‑Admin:
 *   - Lombok @Data for getters/setters.
 *   - @Builder for fluent API.
 *   - @NoArgsConstructor / @AllArgsConstructor for JPA and testing.
 *   - Relationship to HospitalType is excluded from toString/equals/hashCode to avoid recursion.
 */
@Entity
@Table(name = "hospital")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Hospital {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "name", length = 255, nullable = false)
    private String name;

    @Column(name = "registration_number", length = 50, nullable = false, unique = true)
    private String registrationNumber;

    // Many‑to‑one relationship to HospitalType
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "type_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private HospitalType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "operational_status", nullable = false, length = 10)
    private HospitalOperationalStatus operationalStatus;

    @Column(name = "year_of_establishment", nullable = false)
    @Convert(converter = YearAttributeConverter.class)
    private Integer yearOfEstablishment;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "access_restriction", nullable = false, length = 20)
    private HospitalAccessRestriction accessRestriction;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
