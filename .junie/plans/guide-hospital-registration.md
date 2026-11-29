---
sessionId: session-261129-151046-1xyi
---

# Requirements

### Goal
Diagnose and fix the HTTP 500 preventing hospital registration, then verify registration succeeds when the required services are available.

### Scope
- Use the already verified application endpoint and supported license document to investigate the reproduced failure.
- Inspect the registration request path, service dependencies, configuration, and application logs; do not assume the multipart request is the cause.
- Make minimal source/configuration changes only when supported by the diagnosed cause; do not repair database history or repeat registration without evidence and a safe unique test case.
- Verify the targeted fix and report any external prerequisite that prevents end-to-end success.

# Technical Design

### Verified Endpoint
`HospitalRegistrationController.java` maps `POST /api/v1/hospital-admin/registrations`, consumes multipart form data, and requires parts named `request` (JSON) and `licenseDocument` (PDF/JPG/JPEG/PNG, max 10 MB). Success returns HTTP `201`; the controller stores the upload before invoking registration.

### Guidance Flow
The license document and multipart request have already been validated, and the endpoint returned HTTP `500`. Determine the failing stage from available application output and source/configuration evidence, fix only the demonstrated issue, then validate without repeating side-effecting registration unless safe and necessary. Avoid exposing credentials and avoid database repair unless schema state is verified.

# Delivery Steps

### ✓ Step 1: Prepare the local registration test
The application and request inputs are ready for a safe test submission.
- Confirm the Spring Boot application has started successfully; if Flyway validation still stops startup, resolve that before calling the endpoint.
- Confirm the sample license document exists at the path to be used and is a supported file type under 10 MB.
- Use unique registration, license, employee, and email values if earlier attempts may have created records.

### ✓ Step 2: Diagnose the registration failure
Identify the most likely failure stage and record evidence and remaining uncertainty.
- The active local profile points Keycloak at `localhost:8089`; that port is unreachable in the current environment, while the application's process-specific override and request stack trace are unavailable.
- Preserve existing data and avoid duplicate side effects; do not infer database failure or repair Flyway history without schema evidence.

### ✓ Step 3: Apply and verify a focused fix
Make the smallest justified source/configuration change and validate its effect.
- Align the local profile with the configured, reachable UAT Keycloak endpoint and its existing pinned certificate; allow its URL and credentials to be supplied through environment variables.
- Focused Keycloak configuration and TLS tests pass; no side-effecting registration was repeated.
- A live `201` still requires valid Keycloak admin credentials in the application environment and a restarted application; the registration exception log remains unavailable.