package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * JPA entity for the {@code hospital_statutory} table.
 * One-to-one relationship with {@link Hospital} (hospital_id is PK).
 */
@Entity
@Table(name = "hospital_statutory")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalStatutory {

    @Id
    @Column(name = "hospital_id", nullable = false)
    private Long hospitalId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_id", insertable = false, updatable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Hospital hospital;

    @Column(name = "gstin", length = 15)
    private String gstin;

    @Column(name = "pan", length = 10)
    private String pan;

    @Column(name = "bank_account_holder", length = 100)
    private String bankAccountHolder;

    @Column(name = "bank_account_number", length = 30)
    private String bankAccountNumber;

    @Column(name = "ifsc", length = 11)
    private String ifsc;
}
