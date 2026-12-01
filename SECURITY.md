# Security Policy

## Reporting a Vulnerability

If you discover a security vulnerability in SmartAttend, please do **not** open a public GitHub issue with exploit details.

Instead, report it privately to the repository maintainer via GitHub Security Advisories (`Security` -> `Advisories` -> `Report a vulnerability`) and include:

- Steps to reproduce or proof-of-concept
- Affected endpoint, component, or configuration
- Potential impact assessment

## Built-in Security Controls

- **Passwords:** BCrypt with cost factor 12; minimum 8 characters with letter + digit policy; account lockout after consecutive failed login attempts.
- **JWT & Session Lifecycle:** Short-lived HMAC-SHA256 access tokens (in memory on client) + opaque 7-day rotating refresh tokens stored hashed (`SHA-256`) in MySQL and revocable on logout/disable.
- **Anti-Proxy Attendance:** HMAC-SHA256 rotating QR + 6-digit code bound to session + epoch window, single-device binding per student, cross-student device reuse detection, optional Haversine room geofencing, and per-user rate limiting (10 req/min).
- **Tamper-Evident Audit Chain:** Append-only `audit_logs` linked by SHA-256 hash chain with MySQL `BEFORE UPDATE` / `BEFORE DELETE` triggers and `GET /api/admin/audit/verify`.
- **Production Hardening:** `prod` Spring profile disables Swagger UI/API docs by default, hides internal error stack traces, validates secrets at startup, neutralizes CSV formula injection in exports, and runs backend containers as non-root.
