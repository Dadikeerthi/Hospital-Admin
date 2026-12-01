package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;

/**
 * JPA entity for the {@code doctor_hospital} table.
 */
@Entity
@Table(name = "doctor_hospital",
       uniqueConstraints = {@UniqueConstraint(columnNames = {"doctor_id", "hospital_id"})})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoctorHospital {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Hospital hospital;

    @Column(name = "doctor_id")
    private Long doctorId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_profile_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private DoctorProfile doctorProfile;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "association_status", nullable = false, length = 10)
    private DoctorHospitalAssociationStatus associationStatus;

    @Column(name = "linked_at")
    private LocalDateTime linkedAt;
}
