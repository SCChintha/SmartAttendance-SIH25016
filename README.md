# SmartAttend — Anti-Proxy College Attendance Management System

SmartAttend (`SIH25016`) is a production-grade, multi-role college attendance platform built with **Java 21 / Spring Boot 3.3 / MySQL 8 / Flyway** and **React 18 / Vite / Tailwind CSS / TanStack Query / Recharts**.

It eliminates proxy attendance through **20-second rotating HMAC-SHA256 QR codes & 6-digit OTPs**, **single-device cryptographic binding**, **cross-student device reuse blocking**, **Haversine classroom geofencing**, **live STOMP WebSocket rosters**, and a **SHA-256 tamper-evident audit ledger** enforced by MySQL triggers.

- **Repository:** https://github.com/SCChintha/SmartAttendance-SIH25016
- **Unified Web Application:** Opening `/` launches SmartAttend's interactive showcase (live rotating QR simulator, 75% shortage recovery calculator, 8-step anti-proxy pipeline tester, and SHA-256 audit-chain verifier) directly integrated with `/login`, `/signup`, and the Student, Faculty, and Admin portals.

---

## Table of Contents

1. [System Architecture](#system-architecture)
2. [Core Flows & Security Design](#core-flows--security-design)
3. [Database Schema (19 Tables)](#database-schema-19-tables)
4. [Role Capabilities & Business Rules](#role-capabilities--business-rules)
5. [Project Structure](#project-structure)
6. [REST & WebSocket API Reference](#rest--websocket-api-reference)
7. [Cloud Deployment (Azure + Vercel + GHCR)](#cloud-deployment-azure--vercel--ghcr)
8. [Local Development Setup](#local-development-setup)
9. [Dev Seed Accounts](#dev-seed-accounts)
10. [Testing & CI Pipeline](#testing--ci-pipeline)

---

## System Architecture

```mermaid
flowchart LR
    U["Web & Mobile Browsers (Admin, Faculty, Student)"] -->|HTTPS SPA| V["Vercel Edge CDN (React 18 + Vite)"]
    U -->|"HTTPS REST (/api/**)"| ACA["Azure Container Apps (Spring Boot 3.3 / Java 21)"]
    U -->|"WSS STOMP (/ws)"| ACA
    ACA -->|"JDBC + SSL (sslMode=REQUIRED)"| DB[("Azure MySQL 8.0 Flexible Server (19 Tables + Flyway V1-V6)")]
    GH["GitHub Actions CI (ci.yml)"] -->|"Test + Package + Push"| GHCR["GitHub Container Registry (ghcr.io/scchintha/smartattend-api)"]
    GHCR -->|"Pull Image"| ACA
```

### Tech Stack Overview

| Layer | Technologies | Key Responsibilities |
|---|---|---|
| **Backend API** | Java 21, Spring Boot 3.3.6, Spring Security 6, `jjwt` 0.12.6, Spring Data JPA, Spring Validation | Stateless JWT auth, RBAC, 8-step attendance validation, STOMP WebSockets, schedulers, analytics |
| **Database & Migrations** | MySQL 8.0, Flyway (`V1`–`V6`), Hibernate `ddl-auto=validate` | Schema integrity, strict FKs & unique constraints, `BEFORE UPDATE/DELETE` immutability triggers |
| **Data & Docs** | Apache POI 5.3 (XLSX), OpenCSV 5.9, `springdoc-openapi` 2.6, Spring Actuator | CSV bulk imports, formula-safe CSV/XLSX exports, Swagger UI (`/swagger-ui.html`), `/actuator/health` |
| **Frontend SPA** | React 18, Vite 5, React Router v6, TanStack Query v5, Axios, React Hook Form + Zod, Tailwind CSS | Role-guarded portals, in-memory access tokens + refresh interceptor, camera QR & live charts |
| **QR & Charts** | `html5-qrcode`, `qrcode.react`, `@stomp/stompjs`, Recharts | Projector rotating QR display, mobile camera scanner + OTP fallback, live analytics |
| **Cloud & CI/CD** | GitHub Actions, GHCR, Azure Container Apps, Azure MySQL 8, Vercel | Automated tests, Testcontainers verification, non-root Docker builds, SPA edge hosting |

---

## Core Flows & Security Design

### 1. Authentication, Onboarding & JWT Refresh Flow

Public signup is restricted to `STUDENT` and `FACULTY`. Admin accounts are bootstrapped from environment variables (`AdminSeeder`) and can provision additional admins from inside the Admin portal.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as "React SPA (Client)"
    participant API as "Spring Boot AuthController"
    participant DB as "MySQL 8 (users + refresh_tokens)"

    User->>UI: Submit Signup / Login
    UI->>API: POST /api/auth/login or /signup
    API->>DB: Verify BCrypt(12), lockout (5 fails -> 15m), issue rotated refresh token hash
    API-->>UI: accessToken (15m JWT in memory) + refreshToken (7d in localStorage) + user

    alt user.status == PENDING_PROFILE
        UI->>User: Force redirect to /profile-setup
        User->>API: PUT /api/profile/student or /faculty
        API->>DB: Create profile + enrollments/mappings -> set status = ACTIVE
    end

    Note over UI,API: Subsequent API calls attach Authorization Bearer JWT
    UI->>API: Protected API Request
    API-->>UI: 401 Unauthorized (access JWT expired)
    UI->>API: POST /api/auth/refresh (single-flight retry queue)
    API->>DB: Revoke old refresh hash, issue new pair
    API-->>UI: New accessToken + refreshToken -> retry original request
```

---

### 2. Live Session Lifecycle & 8-Step Anti-Proxy Attendance Pipeline

Scheduled sessions are auto-generated nightly at `00:05` (`SessionScheduler`) and on demand. Faculty open a session within `[start_time - 10 min, end_time]`, project the rotating QR + 6-digit OTP, and watch check-ins arrive live over STOMP (`/topic/sessions/{id}`).

```mermaid
flowchart TD
    S["1. SessionScheduler / On-Demand creates SCHEDULED session + qr_secret"] --> O["2. Faculty opens session within start_time - 10m to end_time"]
    O --> QR["3. Projector rotating QR + 6-digit OTP (every 20s via HMAC-SHA256)"]
    QR --> M["4. Student POST /api/student/attendance/mark (Rate limit: 10 req/min -> 429)"]

    M --> C1{"Check 1: Session OPEN and now <= closes_at?"}
    C1 -->|No| E1["400 SESSION_NOT_OPEN"]
    C1 -->|Yes| C2{"Check 2: Student and Enrollment ACTIVE?"}
    C2 -->|No| E2["403 STUDENT_NOT_ACTIVE / STUDENT_NOT_ENROLLED"]
    C2 -->|Yes| C3{"Check 3: Duplicate record for session + student?"}
    C3 -->|Yes| E3["409 ALREADY_MARKED"]
    C3 -->|No| C4{"Check 4: HMAC QR or OTP valid in current or prev window?"}
    C4 -->|No| E4["400 INVALID_TOKEN"]
    C4 -->|Yes| C5{"Check 5: First device OR matches ACTIVE device_hash?"}
    C5 -->|No| E5["403 DEVICE_FLAGGED + Audit"]
    C5 -->|Yes| C6{"Check 6: Same device_hash used by another student?"}
    C6 -->|Yes| E6["403 PROXY_SUSPECTED + Audit"]
    C6 -->|No| C7{"Check 7: Geofence enforced? Haversine <= room radius"}
    C7 -->|Fail| E7["403 GEO_FAIL + Audit"]
    C7 -->|Pass| C8["Check 8: now > opened_at + late_after_minutes -> LATE else PRESENT"]

    C8 --> SAVE["Persist attendance_record + Audit Log + STOMP /topic/sessions/{id}"]
    SAVE --> CLOSE["Faculty Close / Auto-Close (30s): AUTO_ABSENT + Recompute Alerts"]
```

---

### 3. Tamper-Evident Audit Hash Chain Flow

Every security-critical action (logins, failures, signups, profile completion, mapping approvals, session open/close/cancel, attendance marks, manual overrides, device resets, settings edits, CSV imports, and report exports) appends an immutable row to `audit_logs`.

```mermaid
flowchart LR
    G["Genesis prev_hash: 0000... (64 zeros)"] --> R1["Seq #1: ADMIN_SEEDED — record_hash = SHA-256(...)"]
    R1 --> R2["Seq #2: SESSION_OPENED — prev_hash = R1.record_hash"]
    R2 --> R3["Seq #3: ATTENDANCE_MARKED — prev_hash = R2.record_hash"]
    R3 --> V["GET /api/admin/audit/verify — Re-walks sequence, JSON & SHA-256"]
    T["MySQL Triggers (V6): BEFORE UPDATE / DELETE -> SQLSTATE 45000"] -.->|Blocks Tampering| R2
```

---

## Database Schema (19 Tables)

All timestamps are persisted in **UTC (`DATETIME(3)`)**; schema changes are managed strictly by Flyway (`spring.jpa.hibernate.ddl-auto=validate`).

```mermaid
erDiagram
    users ||--o{ refresh_tokens : holds
    users ||--o| student_profiles : owns
    users ||--o| faculty_profiles : owns
    users ||--o{ audit_logs : performs

    departments ||--o{ sections : contains
    departments ||--o{ subjects : offers
    academic_terms ||--o{ sections : scopes
    academic_terms ||--o{ course_offerings : scopes
    subjects ||--o{ course_offerings : instantiates
    sections ||--o{ course_offerings : schedules

    faculty_profiles ||--o{ faculty_mappings : requests
    course_offerings ||--o{ faculty_mappings : maps
    student_profiles ||--o{ enrollments : enrolls
    course_offerings ||--o{ enrollments : accepts

    course_offerings ||--o{ timetable_slots : slots
    faculty_profiles ||--o{ timetable_slots : teaches
    rooms ||--o{ timetable_slots : hosts

    timetable_slots ||--o{ attendance_sessions : generates
    attendance_sessions ||--o{ attendance_records : records
    student_profiles ||--o{ attendance_records : marks
    student_profiles ||--o{ registered_devices : binds
    student_profiles ||--o{ attendance_alerts : triggers
    course_offerings ||--o{ attendance_alerts : tracks
```

<details>
<summary><strong>View all 19 tables across Flyway migrations V1–V6</strong></summary>

| Migration | Tables / Objects Created |
|---|---|
| `V1__init.sql` | `users`, `refresh_tokens`, `departments`, `academic_terms`, `sections`, `subjects`, `rooms` |
| `V2__profiles_and_offerings.sql` | `student_profiles`, `faculty_profiles`, `course_offerings`, `faculty_mappings`, `enrollments` |
| `V3__timetable_and_sessions.sql` | `timetable_slots` (indexed by `day_of_week, start_time`), `attendance_sessions` |
| `V4__devices_records_and_alerts.sql` | `registered_devices`, `attendance_records` (unique `(session_id, student_id)`), `attendance_alerts` |
| `V5__settings_and_audit_logs.sql` | `system_settings`, `audit_logs` (unique `sequence_no`, canonical `details_json`, `prev_hash`, `record_hash`) |
| `V6__audit_immutability_and_seed.sql` | MySQL `BEFORE UPDATE` & `BEFORE DELETE` triggers on `audit_logs` + seeded default `system_settings` |

</details>

---

## Role Capabilities & Business Rules

### Business Math
- **Attendance %:** `(PRESENT + LATE) / (CLOSED sessions - EXCUSED - CANCELLED) * 100` rounded to `2` decimals (`null` / `"N/A"` when `0` conducted). `LATE` counts as attended.
- **Classes Needed to Reach Threshold `t`:** `max(0, ceil((t * N - A) / (1 - t)))` where `N = conducted`, `A = attended`, `t = min_attendance_percent / 100`.
- **CSV Export Hardening:** All exported CSV cells starting with `=`, `+`, `-`, `@`, `\t`, or `\r` are neutralized against Excel formula injection (`ExportService`).

### Portal Breakdown

| Role | Routes | Key Features |
|---|---|---|
| **Public / Showcase** | `/`, `/login`, `/signup`, `/profile-setup` | Interactive QR/OTP simulator, shortage calculator, 8-step validation demo, SHA-256 chain tamper test, role-restricted signup, lockout guard |
| **Student** | `/student`, `/student/mark`, `/student/subjects/:offeringId`, `/student/alerts` | Today's sessions, camera QR scanner + 6-digit OTP fallback + optional GPS capture, per-subject %, recovery target, monthly chart, history, alerts, CSV export |
| **Faculty** | `/faculty`, `/faculty/mappings`, `/faculty/sessions/:id`, `/faculty/analytics` | Subject mapping requests, open/close/cancel sessions, projector rotating QR + countdown, live STOMP WebSocket roster, audited overrides (min 10-char reason), offering analytics & exports |
| **Admin** | `/admin`, `/admin/users`, `/admin/catalog`, `/admin/timetable`, `/admin/approvals`, `/admin/settings`, `/admin/audit`, `/admin/imports`, `/admin/exports` | Institution KPIs, section bars, 30-day trend, day heatmap, proxy/geo security feed, user enable/disable, admin creation, device reset, catalog CRUD, overlap-checked timetable grid, settings, hash-chain verification, CSV imports, CSV/XLSX reports |

---

## Project Structure

```text
SmartAttendance-SIH25016/
├── .github/
│   ├── workflows/ci.yml              # Backend tests, frontend build, GHCR Docker publish
│   └── dependabot.yml                # Automated Maven, npm, Docker, Actions updates
├── backend/
│   ├── Dockerfile                    # Multi-stage Maven + non-root Temurin 21 JRE image
│   ├── pom.xml                       # Spring Boot 3.3.6, JPA, Security, WS, Flyway, POI, OpenCSV
│   └── src/
│       ├── main/java/com/smartattend/
│       │   ├── analytics/            # Native aggregate analytics queries & DTOs
│       │   ├── attendance/           # Marking (8-step), rate limiter, device binding, alerts, overrides
│       │   ├── audit/                # SHA-256 chained AuditService, SettingsService
│       │   ├── auth/                 # AuthController, AuthService, AdminSeeder
│       │   ├── catalog/              # Departments, Terms, Sections, Subjects, Rooms, Offerings
│       │   ├── common/               # BaseEntity, HashUtils, IpUtils + exception/ (GlobalExceptionHandler)
│       │   ├── config/               # AppProperties, DevDataSeeder, OpenApiConfig
│       │   ├── export/               # Formula-safe CSV & Apache POI XLSX exports
│       │   ├── imports/              # Bulk student & timetable CSV importers
│       │   ├── profile/              # Student/Faculty profiles, enrollments, mappings
│       │   ├── realtime/             # STOMP WebSocketConfig (JWT CONNECT auth) & publisher
│       │   ├── security/             # SecurityConfig, JwtService, JwtAuthenticationFilter
│       │   ├── session/              # SessionService, QrTokenService, SessionScheduler
│       │   ├── timetable/            # Overlap-validated TimetableSlot CRUD
│       │   └── user/                 # User, RefreshToken, UserAdminController/Service
│       ├── main/resources/
│       │   ├── application.properties       # Base config, .env import, PORT/Actuator
│       │   ├── application-dev.properties   # Dev seeding defaults & local JWT fallback
│       │   ├── application-prod.properties  # Hardened prod config (Swagger off, errors hidden)
│       │   └── db/migration/V1..V6__*.sql   # Flyway MySQL 8 migrations + audit triggers
│       └── test/java/com/smartattend/       # Unit tests + Testcontainers MySQL 8 integration test
├── frontend/
│   ├── vercel.json                   # Vercel SPA rewrites, security headers, asset caching
│   ├── package.json                  # React 18, Vite, TanStack Query, Recharts, Tailwind
│   └── src/
│       ├── api/                      # Axios client (in-memory JWT + 401 refresh) & endpoints
│       ├── auth/                     # AuthContext provider & hooks
│       ├── components/
│       │   ├── landing/              # HeroQrSimulator, RolePortalsShowcase, AntiProxyPipeline, AuditChainVerifier
│       │   └── *.jsx                 # AppLayout, RouteGuards, DataTable, StatCard, ChartCard, ConfirmDialog, ToastProvider
│       ├── hooks/                    # useSessionSocket (STOMP over WebSocket)
│       ├── pages/
│       │   ├── LandingPage.jsx, LoginPage.jsx, SignupPage.jsx, ProfileSetupPage.jsx
│       │   ├── student/              # StudentDashboardPage, MarkAttendancePage, SubjectDetailPage, StudentAlertsPage
│       │   ├── faculty/              # FacultyDashboardPage, FacultyMappingsPage, SessionControlPage, FacultyAnalyticsPage
│       │   └── admin/                # AdminDashboard, Users, Catalog, Timetable, Approvals, Settings, AuditLog, Imports, Exports
│       └── utils/                    # device fingerprint, formatting, pure-JS sha256
├── .env.example                      # Safe template of required environment variables
├── .gitattributes / .gitignore       # LF normalization & strict secret/build exclusions
├── SECURITY.md                       # Security controls & vulnerability disclosure policy
└── README.md
```

---

## REST & WebSocket API Reference

All REST endpoints live under `/api` (OpenAPI/Swagger available at `/swagger-ui.html` in `dev` profile; healthcheck at `/actuator/health`):

<details>
<summary><strong>View full REST & STOMP endpoint map</strong></summary>

| Domain | Endpoints | Access |
|---|---|---|
| **Auth** | `POST /auth/signup`, `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout`, `GET /auth/me` | Public (signup/login/refresh/logout) / Authenticated (`me`) |
| **Profile** | `GET /profile/me`, `PUT /profile/student`, `PUT /profile/faculty` | Authenticated / Role-scoped |
| **Catalog** | `GET/POST/DELETE /departments`, `/sections`, `/subjects`, `/rooms`, `/offerings`, `GET/POST/PUT/DELETE /terms` | Read: Authenticated · Write: `ADMIN` |
| **Student** | `GET /student/offerings/available`, `POST/DELETE /student/enrollments`, `GET /student/today`, `GET /student/attendance/summary`, `GET /student/analytics`, `GET /student/attendance/offerings/{id}/history`, `GET /student/alerts`, `POST /student/alerts/{id}/acknowledge`, `POST /student/attendance/mark` | `STUDENT` |
| **Faculty** | `POST/GET /faculty/mappings`, `GET /faculty/today`, `POST /faculty/sessions/{id}/open\|close\|cancel`, `GET /faculty/sessions/{id}/qr`, `GET /faculty/sessions/{id}/records`, `PUT /faculty/sessions/{id}/records/{studentId}`, `GET /faculty/analytics/overview`, `GET /faculty/offerings/{id}/analytics` | `FACULTY` (with offering ownership checks) |
| **Admin** | `GET /admin/mappings`, `PUT /admin/mappings/{id}/decision`, `GET /admin/users`, `PUT /admin/users/{id}/status`, `POST /admin/users/{id}/enable\|disable`, `POST /admin/users/admins`, `POST /admin/devices/{studentId}/reset`, `GET/POST/PUT/DELETE /admin/timetable-slots`, `GET/PUT /admin/settings`, `GET /admin/analytics/overview`, `GET /admin/audit`, `GET /admin/audit/verify`, `POST /admin/import/students`, `POST /admin/import/timetable` | `ADMIN` |
| **Exports** | `GET /export/attendance`, `GET /export/student/{id}`, `GET /export/shortage` | `ADMIN` / `FACULTY` / `STUDENT` (scoped by role & ownership) |
| **WebSocket** | STOMP endpoint `/ws` (JWT in `CONNECT` `Authorization` header) → subscribe `/topic/sessions/{id}` | Authenticated Faculty |

</details>

---

## Cloud Deployment (Azure + Vercel + GHCR)

### 1. Publish Backend Image to GHCR
On every push to `main`, [ci.yml](.github/workflows/ci.yml) publishes `ghcr.io/scchintha/smartattend-api:latest`.
Under GitHub **Packages → `smartattend-api` → Package settings**, ensure visibility is **Public** so Azure Container Apps pulls it without a paid registry.

### 2. Provision Azure MySQL 8 + Container App (Azure Cloud Shell PowerShell)
Open **`https://portal.azure.com`** → **Cloud Shell (`>_`)** → **PowerShell**:

```powershell
az extension add --name containerapp --upgrade -y
az provider register --namespace Microsoft.DBforMySQL --wait
az provider register --namespace Microsoft.App --wait
az provider register --namespace Microsoft.OperationalInsights --wait

$RG = "smartattend-rg"
$LOC = "southeastasia"
$DB_SERVER = "smartattend-db-$(Get-Random -Minimum 1000 -Maximum 9999)"
$DB_USER = "smartattendadmin"
$DB_PASS = "<StrongDbPassword!2026>"
$ADMIN_EMAIL = "<your-admin-email>"
$ADMIN_PASSWORD = "<StrongAdminPass1>"
$ADMIN_NAME = "System Administrator"

az group create -n $RG -l $LOC

# Azure MySQL Flexible Server (log_bin_trust_function_creators defaults to ON for V6 triggers)
az mysql flexible-server create -g $RG -n $DB_SERVER -l $LOC --admin-user $DB_USER --admin-password $DB_PASS --sku-name Standard_B1ms --tier Burstable --version 8.0.21 --storage-size 20 --public-access 0.0.0.0 --yes

az containerapp env create -n smartattend-env -g $RG -l $LOC

$JWT_SECRET = (-join ((1..32) | ForEach-Object { "{0:x2}" -f (Get-Random -Maximum 256) }))
$DB_URL = "jdbc:mysql://$DB_SERVER.mysql.database.azure.com:3306/smartattend?createDatabaseIfNotExist=true&sslMode=REQUIRED&serverTimezone=UTC"

az containerapp create -n smartattend-api -g $RG --environment smartattend-env --image ghcr.io/scchintha/smartattend-api:latest --ingress external --target-port 8080 --cpu 0.5 --memory 1.0Gi --min-replicas 0 --max-replicas 1 --env-vars "PORT=8080" "SPRING_PROFILES_ACTIVE=prod" "APP_TIMEZONE=Asia/Kolkata" "JWT_SECRET=$JWT_SECRET" "DB_URL=$DB_URL" "DB_USERNAME=$DB_USER" "DB_PASSWORD=$DB_PASS" "FRONTEND_ORIGIN=http://localhost:3000" "ADMIN_EMAIL=$ADMIN_EMAIL" "ADMIN_PASSWORD=$ADMIN_PASSWORD" "ADMIN_NAME=$ADMIN_NAME"

$BACKEND_FQDN = az containerapp show -n smartattend-api -g $RG --query "properties.configuration.ingress.fqdn" -o tsv
curl -i "https://$BACKEND_FQDN/actuator/health"
```
> Use `--min-replicas 0` for \$0 idle scaling (wakes on `/actuator/health` in ~15–20s), or `--min-replicas 1` to keep an instant warm container using Azure credits. Set `SPRING_PROFILES_ACTIVE=dev` instead of `prod` if you want demo faculty/student accounts seeded.

### 3. Deploy Frontend on Vercel ([frontend/vercel.json](frontend/vercel.json))
1. Import **`SCChintha/SmartAttendance-SIH25016`** on **Vercel** with **Root Directory = `frontend`**.
2. Set Environment Variables:
   - `VITE_API_BASE_URL` = `https://<your-container-app-fqdn>/api`
   - `VITE_WS_URL` = `wss://<your-container-app-fqdn>/ws`
3. Deploy and set `FRONTEND_ORIGIN` on Azure to your Vercel domain:
   ```powershell
   az containerapp update -n smartattend-api -g smartattend-rg --set-env-vars "FRONTEND_ORIGIN=https://<your-app>.vercel.app,http://localhost:3000"
   ```

---

## Local Development Setup

### Prerequisites
- **Java 21+** and **Maven 3.9+**
- **MySQL 8.0** running on `localhost:3306`
- **Node.js 20+** and **npm**

### 1. Start MySQL
```powershell
# Windows
Start-Service MySQL80
```
```bash
# macOS / Linux
sudo systemctl start mysql
```

### 2. Configure `.env` & Run Backend (`backend/`)
Spring Boot automatically imports `.env` via `spring.config.import`:
```bash
cp .env.example .env
# Edit .env and set DB_PASSWORD, JWT_SECRET (32+ chars), ADMIN_EMAIL, ADMIN_PASSWORD
cd backend
mvn spring-boot:run
```
- API: `http://localhost:8080` · Health: `http://localhost:8080/actuator/health` · Swagger UI (`dev`): `http://localhost:8080/swagger-ui.html`

### 3. Run Frontend (`frontend/`)
```bash
cd frontend
npm install
npm run dev
```
- App: `http://localhost:3000` (Vite proxies `/api` and `/ws` to `http://localhost:8080`).

---

## Dev Seed Accounts

When running with `SPRING_PROFILES_ACTIVE=dev`, `AdminSeeder` and `DevDataSeeder` populate:

| Role | Email | Password | Notes |
|---|---|---|---|
| **Admin** | From `ADMIN_EMAIL` (default `admin@smartattend.edu`) | From `ADMIN_PASSWORD` (`Admin@1234`) | Full institution control |
| **Faculty** | `faculty1@smartattend.edu`, `faculty2@smartattend.edu` | `Faculty@123` | Approved CSE & ECE offerings |
| **Students** | `student1@smartattend.edu` … `student20@smartattend.edu` | `Student@123` | 10 CSE (`23CS001`–`010`) + 10 ECE (`23EC011`–`020`) |

---

## Testing & CI Pipeline

GitHub Actions ([.github/workflows/ci.yml](.github/workflows/ci.yml)) runs automatically on every push and pull request to `main`/`master`:
1. **`backend`:** `mvn -B test` (unit tests: `QrTokenServiceTest`, `AttendanceMathTest`, `AuditHashChainTest` + end-to-end Testcontainers MySQL 8 integration test `SmartAttendIntegrationTest`) and `mvn -B package -DskipTests`.
2. **`frontend`:** `npm ci` and `npm run build`.
3. **`backend-image`:** Builds [backend/Dockerfile](backend/Dockerfile) and pushes to GHCR on `main` pushes.

```bash
# Run locally
cd backend && mvn test
cd frontend && npm run build
```
