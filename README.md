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
- **Container & Export Hardening:** Backend Docker image runs as non-root (`spring`), exposes `/actuator/health` without sensitive details, Nginx adds strict security headers, and CSV exports neutralize formula injection (`=`, `+`, `-`, `@`).

---

## Option 1: Run with Docker Compose

1. Copy `.env.example` to `.env` at the repository root and update secrets (`DB_PASSWORD`, `JWT_SECRET`, `ADMIN_PASSWORD`):
   ```bash
   cp .env.example .env
   ```
2. Start MySQL 8, the Spring Boot backend, and the Nginx-served React frontend:
   ```bash
   docker compose up --build
   ```
3. Open the application:
   - Frontend: `http://localhost:3000`
   - Backend Healthcheck: `http://localhost:8080/actuator/health`
   - Swagger UI (dev profile): `http://localhost:8080/swagger-ui.html`

---

## Option 2: Run Locally Without Docker

### Prerequisites
- **Java 21+** and **Maven 3.9+**
- **MySQL 8.0** running on `localhost:3306`
- **Node.js 20+** and **npm**

### 1. Start MySQL
Make sure MySQL 8.0 is running on `localhost:3306`. On Windows:
```powershell
Start-Service MySQL80
```
On macOS/Linux:
```bash
sudo systemctl start mysql
```

### 2. Configure `.env` & Start the Backend (`backend/`)
Copy `.env.example` to `.env` at the repository root and set `DB_PASSWORD`, `JWT_SECRET`, and `ADMIN_*` (`SPRING_PROFILES_ACTIVE=dev` by default). Spring Boot automatically imports `.env` via `spring.config.import`.

```bash
cp .env.example .env
cd backend
mvn spring-boot:run
```
- API runs on `http://localhost:8080`
- Healthcheck: `http://localhost:8080/actuator/health`
- Swagger UI (`dev` profile): `http://localhost:8080/swagger-ui.html`

### 3. Start the Frontend (`frontend/`)
Open a second terminal:
```bash
cd frontend
npm install
npm run dev
```
- Frontend runs on `http://localhost:3000` (Vite proxies `/api` and `/ws` to `http://localhost:8080`).

---

## Going Live (Production Deployment)

Before deploying SmartAttend to a live server or cloud platform (AWS/DigitalOcean/Render/Railway/VPS + Vercel/Nginx):

1. **Set production profile & strong secrets:**
   - `SPRING_PROFILES_ACTIVE=prod` (disables demo data seeding and disables Swagger UI by default).
   - `JWT_SECRET` — at least 32 random bytes (`openssl rand -base64 48`). Startup fails if missing or too short.
   - `DB_PASSWORD` — strong database password.
   - `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` — initial admin bootstrap credentials (can create more admins inside the app under **Admin → Users**).
2. **Configure origins & HTTPS:**
   - Set `FRONTEND_ORIGIN` to your exact HTTPS domain (or comma-separated list, e.g. `https://attend.college.edu,https://www.attend.college.edu`).
   - Run behind TLS/HTTPS (Nginx, Caddy, Cloudflare, or cloud load balancer) — both camera QR scanning (`html5-qrcode`) and browser geolocation require a secure HTTPS origin in production browsers.
3. **Database privileges (Managed MySQL 8.0):**
   - Migration `V6` creates `BEFORE UPDATE`/`BEFORE DELETE` triggers on `audit_logs`. If using binary logging with a non-super user, ensure `log_bin_trust_function_creators=1` on your MySQL parameter group (already enabled in `docker-compose.yml`).
4. **Separate Frontend Hosting (Optional):**
   - If hosting `frontend/` separately on Vercel/Netlify instead of using the included Nginx container, set build-time env vars `VITE_API_BASE_URL=https://api.yourdomain.com/api` and `VITE_WS_URL=wss://api.yourdomain.com/ws`.

---

## Dev Seed Accounts (`dev` profile)

When running with `SPRING_PROFILES_ACTIVE=dev`, `AdminSeeder` and `DevDataSeeder` seed:
- **Admin:** configured via `ADMIN_EMAIL` / `ADMIN_PASSWORD` (default `admin@smartattend.edu` / `Admin@1234`)
- **Faculty:** `faculty1@smartattend.edu` / `Faculty@123`, `faculty2@smartattend.edu` / `Faculty@123`
- **Students:** `student1@smartattend.edu` … `student20@smartattend.edu` / `Student@123`
- **Catalog:** 2 departments (`CSE`, `ECE`), 2 sections, 5 subjects, 2 rooms, and a week of timetable slots.

---

## Running Tests & CI

GitHub Actions (`.github/workflows/ci.yml`) automatically runs backend unit + Testcontainers integration tests, builds the React bundle, and validates Docker/Compose builds on every push and pull request.

### Backend Unit & Testcontainers Integration Tests
```bash
cd backend
mvn test
```
- Unit tests (`QrTokenServiceTest`, `AttendanceMathTest`, `AuditHashChainTest`) run without Docker.
- `SmartAttendIntegrationTest` runs the full `signup → profile → timetable → session → mark → close → audit verify` workflow and role/ownership authorization checks against **Testcontainers MySQL 8.0** when Docker is running.

### Frontend Production Build Check
```bash
cd frontend
npm run build
```
