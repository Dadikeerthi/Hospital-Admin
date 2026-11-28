package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * JPA entity for the {@code hospital_contact} table.
 * One-to-one relationship with {@link Hospital} (hospital_id is unique).
 */
@Entity
@Table(name = "hospital_contact")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_id", nullable = false, unique = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Hospital hospital;

    @Column(name = "primary_phone", length = 20, nullable = false, unique = true)
    private String primaryPhone;

    @Column(name = "secondary_phone", length = 20)
    private String secondaryPhone;

    @Column(name = "email", length = 255, nullable = false, unique = true)
    private String email;

    @Column(name = "website", length = 200)
    private String website;

    @Column(name = "emergency_contact", length = 20)
    private String emergencyContact;
}
