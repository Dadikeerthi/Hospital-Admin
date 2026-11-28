package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * JPA entity for the {@code hospital_address} table.
 * One-to-one relationship with {@link Hospital} (hospital_id is unique).
 */
@Entity
@Table(name = "hospital_address")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    // Unique foreign key to Hospital
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_id", nullable = false, unique = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Hospital hospital;

    @Column(name = "line1", length = 255, nullable = false)
    private String line1;

    @Column(name = "line2", length = 255)
    private String line2;

    @Column(name = "landmark", length = 255)
    private String landmark;

    @Column(name = "city", length = 100, nullable = false)
    private String city;

    @Column(name = "state", length = 100, nullable = false)
    private String state;

    @Column(name = "district", length = 100, nullable = false)
    private String district;

    @Column(name = "country", length = 100, nullable = false, columnDefinition = "VARCHAR(100) DEFAULT 'India'")
    @Builder.Default
    private String country = "India";

    @Column(name = "postal_code", length = 20, nullable = false)
    private String postalCode;
}
