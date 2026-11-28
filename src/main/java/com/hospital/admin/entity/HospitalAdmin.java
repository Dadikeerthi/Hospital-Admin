package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * JPA entity for the {@code hospital_admin} table.
 * Composite foreign key (hospital_id, employee_id) references employee(hospital_id, id).
 * Mapping uses scalar fields for both columns and an optional association to {@link Employee} via employee_id.
 */
@Entity
@Table(name = "hospital_admin")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalAdmin {

    @Id
    @Column(name = "hospital_id", nullable = false)
    private Long hospitalId;

    @Column(name = "employee_id", nullable = false, unique = true)
    private Long employeeId;

    /**
     * Optional association to Employee using employee_id.
     * The composite foreign key cannot be expressed directly in JPA, so we map only the employee_id side.
     */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", referencedColumnName = "id", insertable = false, updatable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Employee employee;
}
