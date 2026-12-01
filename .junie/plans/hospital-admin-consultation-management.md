---
sessionId: session-261129-191621-1fwd
---

# Requirements

### Goal
Plan a HospitalAdmin-owned, hospital-scoped consultation and prescription integration using existing Active Life records as the source of truth. Do not mirror clinical records, create duplicate doctors/appointments/consultations/prescriptions, or modify any Active Life service. This plan is for review only; implementation and database changes wait for approval.

### Acceptance criteria
- Resolve the authenticated `HOSPITAL_ADMIN` to exactly their local hospital, and limit clinical access to doctor profiles that are approved and linked to that hospital.
- Validate the mapping to the canonical Doctor-Service doctor key before using it. Do not treat the current user-supplied `externalDoctorId` as verified.
- Retrieve appointment/consultation and prescription data only through an approved, hospital-authorized downstream contract; preserve the existing license-expiry restriction.
- Expose no Join action and no appointment/consultation completion action. Prescription finalization is separate and remains blocked until a supported downstream operation exists.
- Do not add HospitalAdmin copies of appointments, consultations, prescriptions, or medicine items. Preserve all existing data and Flyway history; do not modify any database or source files before plan approval.

# Technical Design

### Current HospitalAdmin schema
HospitalAdmin is a Spring/JPA service with 12 local entity tables and Flyway migrations through V18 in the repository. The prior startup log in this conversation reported Flyway applying V18, but no IDE database connection is registered in this session, so current live DDL/data cannot be independently verified.

- `hospital` is the hospital master (`id` PK, `type_id` FK to `hospital_type`). `hospital_address` has a unique `hospital_id` FK; `hospital_statutory` uses `hospital_id` as its PK/FK; `hospital_contact` and `hospital_license` reference `hospital` (license history is allowed, with at most one current license enforced by a generated unique key).
- `employee.hospital_id` references `hospital`. `hospital_admin` maps one employee to one hospital (`hospital_id` PK, unique `employee_id`, FKs to both); `verifyHospitalOwnership()` also checks the authenticated employee and hospital mapping agree.
- `doctor_hospital` maps a hospital to a doctor profile: `hospital_id` references `hospital`, `doctor_profile_id` references `doctor_profile`, and `(hospital_id, doctor_profile_id)` is unique. Its `doctor_id` is an external numeric reference without an FK, retained from V9; V14 added the local profile FK and left this external reference nullable.
- `doctor_profile` stores local registration/profile data and has a unique nullable `external_doctor_id`; neither external ID has a cross-service FK. `PlatformAdminDoctorApprovalServiceImpl` currently copies a reviewer-supplied value into these two external-ID fields without validating it against Doctor-Service.
- Supporting tables are `audit_log` (no clinical-record relationship), `otp_verification` (FK to `employee`), and `hospital_type` (referenced by `hospital`). The migration history also includes the V13 type conversion and V16–V18 enum normalization; preserve these migrations and add forward-only migrations if later proven necessary.

### Active Life clinical schema and canonical identifiers
- Doctor-Service `Doctor.id` is the primary key of `doctors`; `Doctor.doctorId` is a distinct registration-system ID and must not be substituted for it. `ConsultationQueueService.today()` binds `doctor.getId()` to `appointments.doctor_id`, establishing `appointments.doctor_id = doctors.id` in the current query path. `appointments.id` is the appointment identifier.
- The available `Appointment` entity maps `appointments.user_id`, optional `family_member_id`, and `doctor_id`. Doctor-Service joins `user_profiles.user_id = appointments.user_id` and optional `family_members.member_id = appointments.family_member_id`. Patient identity is therefore the account plus optional family-member key, not a single confirmed patient ID.
- No separate `consultations` entity/table or appointment-detail endpoint was found in the inspected Doctor-Service flow; its consultation queue is represented by appointment rows. Do not invent a consultation table or consultation ID.
- Prescription writing in `PrescriptionService.save()` checks `(appointments.id, appointments.doctor_id)`, then inserts a `medical_records` row with patient/account and family-member context, doctor name, record type, date and notes. It does not persist `appointment_id`, `consultation_id`, or `doctor_id` on that row, so the requested prescription-to-consultation/doctor FK chain is absent.
- Medicine items are represented by `medical_record_medicines` with `medical_record_id`, medicine name, frequency, dosage, duration, medication form and sequence. `MedicalRecordMedicine` exposes that parent ID, but the inspected Medical-Records migration inventory contains no creation migration for this table. The live table definition and its FK must be verified before depending on it.
- Existing Doctor-Service endpoints are doctor-subject operations: `POST /doctors/consultations/today`, `/dashboard`, `/patients`, and `/prescription`; its security requires `ROLE_DOCTOR`. There is no appointment-detail or prescription finalize/close endpoint. Forwarding a Hospital Admin JWT to these endpoints, impersonating a doctor, or writing directly to their tables is unsupported.

### Proposed relationship diagram
Solid edges are evidenced local/downstream relationships; dashed edges identify missing or unverified links. This is a logical cross-service view, not a proposal to duplicate external tables in HospitalAdmin.

```mermaid
graph LR
  H[HospitalAdmin hospital] -->|1:N hospital_id FK| DH[HospitalAdmin doctor_hospital]
  DH -->|N:1 doctor_profile_id FK| DP[HospitalAdmin doctor_profile]
  DP -.->|external_doctor_id unverified vs doctors.id| D[Doctor-Service doctors]
  D -->|1:N appointments.doctor_id = doctors.id| A[appointments]
  A -.->|no separate table or ID found| C[Consultation resource]
  A -.->|appointment_id absent| MR[Prescription medical_records row]
  C -.->|consultation_id absent| MR
  D -.->|doctor_id absent from record| MR
  MR -->|1:N medical_record_id| MI[medical_record_medicines]
```

### Required migration decision
- No HospitalAdmin migration should create clinical copies or attempt cross-database FKs. Appointment, consultation, prescription, and medicine source tables remain owned by their current services.
- First perform a read-only database/schema audit and verify that both HospitalAdmin external-ID fields, where populated, equal Doctor-Service `doctors.id` for the same approved doctor. If confirmed, no doctor-ID migration is needed; use the existing mapping consistently and document its meaning.
- If that audit cannot verify or reconcile the values, add a forward-only HospitalAdmin migration (next version after the actual Flyway head) for an explicit nullable, unique canonical Doctor-Service doctor ID on `doctor_profile`; backfill only verified mappings and retain old columns for compatibility. No backfill may be inferred from a reviewer-entered value.
- No prescription-link migration is proposed in HospitalAdmin. Persisting `appointment_id`/`consultation_id`/`doctor_id` on the existing prescription record would require a supported change to the owning Active Life data service/schema, which is outside this scope. Until an existing approved contract provides that linkage and finalize behavior, those operations remain blocked.

### Authorization and implementation boundary
Reuse `SecurityConfig`, `HospitalAdminDashboardServiceImpl.verifyHospitalOwnership()`, `WebMvcConfig`, and `LicenseExpiryInterceptor`. Every downstream request must carry an explicitly supported actor/hospital authorization context; downstream validation must independently confirm the canonical doctor, hospital association, appointment ownership, and prescription state. Add a typed client only after an approved existing contract is supplied; do not invent URLs, methods, schema, or state transitions.

# Testing

### Validation approach
- Read-only schema checks compare the effective HospitalAdmin and clinical database DDL to the checked-in migrations/entities and verify the canonical doctor-ID mapping before any migration is considered.
- Unit tests cover authenticated hospital ownership, approved+linked association selection, canonical-ID mismatch/missing-ID fail-closed behavior, patient account/family-member identity, and no downstream call when mapping is unverified.
- After an approved downstream contract exists, integration tests cover hospital-scoped list/filter/details, doctor and appointment ownership, prescription write/finalization state, prescription-item shape, license expiry, and sanitized downstream failures.
- Verify no Join or appointment/consultation completion operation is exposed. Do not claim live integration until the actual supported contract and database schema are available.

# Delivery Steps

### Stage 1: Validate canonical doctor mapping and add a fail-closed HospitalAdmin eligibility resolver
HospitalAdmin produces only a verified set of approved, linked doctor IDs for the authenticated admin's hospital; unverified mappings cannot be used for clinical access.
- Audit the effective schema/data read-only before deciding whether `external_doctor_id` already represents Doctor-Service `doctors.id`.
- Extend `HospitalAdminDashboardService` and `HospitalAdminDashboardServiceImpl` to scope eligible records through `verifyHospitalOwnership()` and require `DoctorProfile.APPROVED`, `DoctorHospital.LINKED`, and a verified canonical ID.
- Add a forward-only migration for an explicit canonical-ID field only if the audit proves existing fields cannot safely serve that purpose; preserve old values and do not add cross-service FKs.
- Add unit tests for owner scope, status filtering, missing/mismatched IDs, and fail-closed behavior.

### Stage 2: Add hospital-scoped consultation retrieval against an approved existing contract
Hospital Admin can retrieve consultation/appointment summaries and details only after a supported downstream API can enforce the required hospital and doctor scope.
- Implement the typed client and HospitalAdmin list/detail facade against a supplied, already-approved contract; do not change Doctor-Service or call its current doctor-only routes.
- Derive the hospital from the authenticated employee; include doctor name and support doctor-name and patient-name filters using the defined account/family-member identity.
- Require approved+linked doctors and canonical `doctors.id` mapping, retain the license guard, and test cross-hospital, unknown appointment, and filter cases.
- Treat this stage as blocked until the downstream contract includes list/filter and detail operations; no consultation table or ID is to be fabricated locally.

### Stage 3: Add prescription write and finalization against an approved existing contract
Hospital Admin can write and finalize prescriptions through the existing business owner without creating duplicate prescription or medicine records.
- Delegate prescription writes to an approved Hospital Admin-capable operation that preserves Doctor-Service validation and the `medical_record_medicines` item structure.
- Add a distinct prescription finalize/close operation only if its existing approved contract defines prescription identity and state transitions; never complete an appointment or consultation.
- Require verified hospital/doctor/appointment ownership on every operation and retain actor audit attribution and license checks.
- Test valid and invalid medicines, duplicate/repeated finalization behavior, unlinked doctors, unrelated appointments, expiry restrictions, and sanitized downstream errors; this stage remains blocked until both operations are supported.