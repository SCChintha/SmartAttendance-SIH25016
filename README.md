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
- **Cloud & CI Hardening:** GitHub Actions ([.github/workflows/ci.yml](.github/workflows/ci.yml)) tests backend & frontend, packages the non-root [backend/Dockerfile](backend/Dockerfile) image, and publishes it to free **GitHub Container Registry (`ghcr.io`)** for **Azure Container Apps**. [frontend/vercel.json](frontend/vercel.json) configures SPA rewrites, security headers, and `/assets/*` caching.

---

## Live Cloud Deployment (Azure Free + Vercel)

### 1. Wait for GHCR Image Publish
After pushing to `main`, wait for the **SmartAttend CI** workflow in GitHub **Actions** to publish `ghcr.io/scchintha/smartattend-api:latest`.  
Under GitHub **Packages → `smartattend-api` → Package settings**, change visibility to **Public** so Azure Container Apps can pull the image without needing a paid Azure Container Registry.

### 2. Provision Azure MySQL 8 + Container App (Azure Cloud Shell)
Open **`https://portal.azure.com`** → **Cloud Shell (`>_`)** → **Bash**:

```bash
RG="smartattend-rg"
LOC="centralindia"
DB_SERVER="smartattend-db-$RANDOM"
DB_USER="smartattendadmin"
DB_PASS="<StrongDbPassword!2026>"

az group create -n "$RG" -l "$LOC"

# MySQL 8 Flexible Server (log_bin_trust_function_creators is ON by default)
az mysql flexible-server create \
  -g "$RG" -n "$DB_SERVER" -l "$LOC" \
  --admin-user "$DB_USER" --admin-password "$DB_PASS" \
  --sku-name Standard_B1ms --tier Burstable \
  --version 8.0.21 --storage-size 20 --yes

az mysql flexible-server firewall-rule create \
  -g "$RG" -n "$DB_SERVER" \
  --rule-name AllowAzureServices \
  --start-ip-address 0.0.0.0 --end-ip-address 0.0.0.0

# Container Apps Environment & Backend App (free GHCR image, managed HTTPS + WebSockets)
az containerapp env create \
  --name smartattend-env \
  --resource-group "$RG" \
  --location "$LOC"

JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')
DB_URL="jdbc:mysql://${DB_SERVER}.mysql.database.azure.com:3306/smartattend?createDatabaseIfNotExist=true&sslMode=REQUIRED&serverTimezone=UTC"

az containerapp create \
  --name smartattend-api \
  --resource-group "$RG" \
  --environment smartattend-env \
  --image ghcr.io/scchintha/smartattend-api:latest \
  --ingress external \
  --target-port 8080 \
  --cpu 0.5 --memory 1.0Gi \
  --min-replicas 1 --max-replicas 1 \
  --env-vars \
    PORT=8080 \
    SPRING_PROFILES_ACTIVE=prod \
    APP_TIMEZONE=Asia/Kolkata \
    JWT_SECRET="$JWT_SECRET" \
    DB_URL="$DB_URL" \
    DB_USERNAME="$DB_USER" \
    DB_PASSWORD="$DB_PASS" \
    FRONTEND_ORIGIN="http://localhost:3000" \
    ADMIN_EMAIL="<your-admin-email>" \
    ADMIN_PASSWORD="<StrongAdminPass1>" \
    ADMIN_NAME="System Administrator"
```
Verify `https://<your-container-app-fqdn>/actuator/health` returns `{"status":"UP"}`.

### 3. Deploy Frontend on Vercel (`frontend/vercel.json`)
1. On **Vercel**, **Add New Project** → import `SCChintha/SmartAttendance-SIH25016`.
2. Set **Root Directory** to `frontend` (Framework: Vite, Build: `npm run build`, Output: `dist`).
3. Add **Environment Variables**:
   - `VITE_API_BASE_URL` = `https://<your-container-app-fqdn>/api`
   - `VITE_WS_URL` = `wss://<your-container-app-fqdn>/ws`
4. Deploy, copy your `https://<your-app>.vercel.app` URL, and update CORS on Azure:
   ```bash
   az containerapp update -n smartattend-api -g "$RG" \
     --set-env-vars FRONTEND_ORIGIN="https://<your-app>.vercel.app"
   ```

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

```bash
# Backend unit & Testcontainers integration tests
cd backend && mvn test

# Frontend production build check
cd frontend && npm run build
```
