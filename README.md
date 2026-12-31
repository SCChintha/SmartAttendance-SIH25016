# SmartAttend

SmartAttend is a production-quality college attendance management system built with **Java 21 / Spring Boot 3.3 / MySQL 8 / Flyway** and **React 18 / Vite / Tailwind CSS / TanStack Query / Recharts**.

- **Unified Web Application:** Opening `http://localhost:3000/` launches SmartAttend's interactive landing showcase (live rotating QR & 6-digit OTP simulator, 75% shortage recovery calculator, 8-step anti-proxy pipeline tester, and SHA-256 audit-chain verifier) seamlessly connected to `/login`, `/signup`, and the Student, Faculty, and Admin portals.

---

## Architecture & Security Highlights

- **Time & Timezones:** All database timestamps (`DATETIME(3)`) and JWT claims are stored in **UTC**. Timetable slot matching and session date generation use the configurable application timezone (`APP_TIMEZONE`, default `Asia/Kolkata`).
- **Database Schema:** Managed exclusively by **Flyway** (`backend/src/main/resources/db/migration/V1__init.sql` … `V6__audit_immutability_and_seed.sql`) with `spring.jpa.hibernate.ddl-auto=validate`.
- **Tamper-Evident Audit Log:** Every sensitive action appends a row to `audit_logs` chained via `SHA-256(prev_hash + sequence_no + actor_user_id + action + entity_type + entity_id + canonical details_json + occurred_at)`. MySQL `BEFORE UPDATE` and `BEFORE DELETE` triggers enforce append-only immutability, and `GET /api/admin/audit/verify` re-walks the entire chain.
- **Rotating QR & Anti-Proxy Attendance:** Sessions generate an HMAC-SHA256 rotating QR token + 6-digit code (`qr_secret` never leaves the backend), validate single-device registration per student (`registered_devices`), reject cross-student device reuse, optionally enforce room Haversine geofencing, rate-limit `POST /api/student/attendance/mark` (10 req/min/user), and broadcast live attendance updates over STOMP WebSocket (`/ws` → `/topic/sessions/{id}`).
- **Frontend Auth Token Storage:** Access JWTs (15 min) are stored **in memory** only (never persisted to `localStorage`), while opaque rotating refresh tokens (7 days) are stored in **`localStorage`** (`smartattend_refresh_token`) so reloads restore the session via `POST /api/auth/refresh`. The Axios interceptor automatically refreshes once on `401` and retries failed requests.
- **Production & Export Hardening:** Backend container (`backend/Dockerfile`) runs as non-root (`spring`), exposes `/actuator/health` without details, Vercel configuration ([frontend/vercel.json](frontend/vercel.json)) applies SPA rewrites + strict security headers, and CSV exports neutralize formula injection (`=`, `+`, `-`, `@`).

---

## Live Cloud Deployment (Aiven MySQL + Render + Vercel)

This repository is pre-configured with [render.yaml](render.yaml) (backend) and [frontend/vercel.json](frontend/vercel.json) (frontend):

### 1. Database — Aiven Free MySQL 8
1. Create a MySQL 8 service on Aiven and copy the **Host**, **Port**, **Database** (`defaultdb`), **User** (`avnadmin`), and **Password**.
2. In Aiven **Service Settings → Advanced Configuration**, enable **`log_bin_trust_function_creators = ON`** so Flyway migration `V6` can create the `audit_logs` immutability triggers.
3. Construct your JDBC URL:
   ```text
   jdbc:mysql://<HOST>:<PORT>/defaultdb?sslMode=REQUIRED&serverTimezone=UTC
   ```

### 2. Backend — Render (`render.yaml`)
1. On Render, choose **New → Blueprint** and connect `SCChintha/SmartAttendance-SIH25016` (or create a Docker Web Service with Root Directory = `backend`).
2. Set the secret environment variables (Render auto-generates `JWT_SECRET` from `render.yaml`):
   - `DB_URL` = your Aiven JDBC URL above
   - `DB_USERNAME` = `avnadmin`
   - `DB_PASSWORD` = your Aiven password
   - `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` = initial Admin credentials
   - `SPRING_PROFILES_ACTIVE` = `prod` *(or `dev` if you want sample demo faculty/students/subjects seeded)*
   - `FRONTEND_ORIGIN` = `https://<your-vercel-app>.vercel.app` *(update right after Vercel deploy)*
3. Wait for `https://<your-render-service>.onrender.com/actuator/health` to return `{"status":"UP"}`.

### 3. Frontend — Vercel (`frontend/vercel.json`)
1. On Vercel, **Add New Project** → import `SCChintha/SmartAttendance-SIH25016`.
2. Set **Root Directory** to `frontend` (Framework Preset: Vite, Build Command: `npm run build`, Output Directory: `dist`).
3. Add **Environment Variables**:
   - `VITE_API_BASE_URL` = `https://<your-render-service>.onrender.com/api`
   - `VITE_WS_URL` = `wss://<your-render-service>.onrender.com/ws`
4. Deploy, copy your `https://<your-app>.vercel.app` URL, and set it as `FRONTEND_ORIGIN` on Render.

---

## Run Locally (Development)

### Prerequisites
- **Java 21+** and **Maven 3.9+**
- **MySQL 8.0** running on `localhost:3306`
- **Node.js 20+** and **npm**

### 1. Start MySQL
On Windows:
```powershell
Start-Service MySQL80
```
On macOS/Linux:
```bash
sudo systemctl start mysql
```

### 2. Configure `.env` & Start Backend (`backend/`)
Copy `.env.example` to `.env` at the repository root and set `DB_PASSWORD`, `JWT_SECRET`, and `ADMIN_*`. Spring Boot automatically imports `.env` via `spring.config.import`.

```bash
cp .env.example .env
cd backend
mvn spring-boot:run
```
- API runs on `http://localhost:8080`
- Healthcheck: `http://localhost:8080/actuator/health`
- Swagger UI (`dev` profile): `http://localhost:8080/swagger-ui.html`

### 3. Start Frontend (`frontend/`)
Open a second terminal:
```bash
cd frontend
npm install
npm run dev
```
- App runs on `http://localhost:3000` (Vite proxies `/api` and `/ws` to `http://localhost:8080`).

---

## Dev Seed Accounts (`dev` profile)

When running with `SPRING_PROFILES_ACTIVE=dev`, `AdminSeeder` and `DevDataSeeder` seed:
- **Admin:** configured via `ADMIN_EMAIL` / `ADMIN_PASSWORD` (default `admin@smartattend.edu` / `Admin@1234`)
- **Faculty:** `faculty1@smartattend.edu` / `Faculty@123`, `faculty2@smartattend.edu` / `Faculty@123`
- **Students:** `student1@smartattend.edu` … `student20@smartattend.edu` / `Student@123`
- **Catalog:** 2 departments (`CSE`, `ECE`), 2 sections, 5 subjects, 2 rooms, and a week of timetable slots.

---

## Running Tests & CI

GitHub Actions ([.github/workflows/ci.yml](.github/workflows/ci.yml)) runs backend unit + Testcontainers integration tests, builds the React bundle, and verifies the Render backend Docker image on every push and pull request.

```bash
# Backend unit & Testcontainers integration tests
cd backend && mvn test

# Frontend production build check
cd frontend && npm run build
```
