package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * JPA entity representing the {@code hospital_type} table.
 * Mirrors the convention used in the HealthApp‑Admin code base:
 *   - Lombok @Data for getters/setters, equals, hashCode, toString.
 *   - @Builder for fluent construction.
 *   - @NoArgsConstructor / @AllArgsConstructor for JPA and test usage.
 */
@Entity
@Table(name = "hospital_type")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "name", length = 100, nullable = false, unique = true)
    private String name;
}
