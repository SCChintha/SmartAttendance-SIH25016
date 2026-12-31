import { useState } from "react";
import { Link } from "react-router-dom";
import {
  Activity,
  ArrowRight,
  ChevronDown,
  ClipboardCheck,
  Copy,
  FileSpreadsheet,
  MapPin,
  Menu,
  QrCode,
  ShieldCheck,
  Smartphone,
  X
} from "lucide-react";
import { useAuth } from "../auth/AuthContext";
import { homeRouteFor } from "../components/RouteGuards";
import { useToast } from "../components/ToastProvider";
import { HeroQrSimulator } from "../components/landing/HeroQrSimulator";
import { RolePortalsShowcase } from "../components/landing/RolePortalsShowcase";
import { AntiProxyPipeline } from "../components/landing/AntiProxyPipeline";
import { AuditChainVerifier } from "../components/landing/AuditChainVerifier";

const CAPABILITIES = [
  {
    icon: QrCode,
    title: "HMAC Rotating QR & 6-Digit OTP",
    desc: "Each session holds a private qr_secret on the backend. Current and immediate-previous 20s windows are accepted using constant-time verification."
  },
  {
    icon: Smartphone,
    title: "Single-Device Binding",
    desc: "Binds each student to one active SHA-256 browser device hash and rejects any device already used by another student in the same session."
  },
  {
    icon: MapPin,
    title: "Haversine Geofencing",
    desc: "Optionally validates classroom proximity against room latitude/longitude and configurable meter radius, logging violations as GEO_FAIL."
  },
  {
    icon: ShieldCheck,
    title: "Tamper-Evident Audit Chain",
    desc: "Append-only audit_logs chained by SHA-256 with MySQL BEFORE UPDATE/DELETE triggers and one-click hash-chain verification."
  },
  {
    icon: Activity,
    title: "STOMP Live Roster & Alerts",
    desc: "Faculty watch check-ins appear live over WebSocket, while session closing auto-marks absentees and refreshes shortage/streak alerts."
  },
  {
    icon: FileSpreadsheet,
    title: "Bulk CSV Imports & Safe Exports",
    desc: "Bulk-onboard students and conflict-checked timetables via CSV, and export attendance or shortage reports in formula-safe CSV or XLSX."
  }
];

const STACK_CARDS = [
  {
    layer: "Backend",
    title: "Java 21 & Spring Boot 3.3",
    desc: "Spring Security 6 (BCrypt-12, jjwt 0.12.x), STOMP WebSocket, Actuator health, and OpenAPI."
  },
  {
    layer: "Database",
    title: "MySQL 8.0 & Flyway",
    desc: "Six versioned SQL migrations (V1–V6) with ddl-auto=validate and immutability triggers."
  },
  {
    layer: "Frontend",
    title: "React 18 & Vite",
    desc: "TanStack Query, React Hook Form + Zod, Recharts analytics, Tailwind CSS, and QR scanning."
  },
  {
    layer: "Cloud & CI",
    title: "Azure, Vercel & GHCR",
    desc: "Azure MySQL 8 Flexible Server, Azure Container Apps via GHCR, Vercel SPA, and GitHub CI."
  }
];

const DEPLOY_SNIPPETS = {
  cloud: [
    "# 1. Database: Azure MySQL 8 Flexible Server (triggers enabled by default)",
    "# 2. Backend: Azure Container Apps pulling ghcr.io/scchintha/smartattend-api:latest",
    "SPRING_PROFILES_ACTIVE=prod",
    "DB_URL=jdbc:mysql://<server>.mysql.database.azure.com:3306/smartattend?createDatabaseIfNotExist=true&sslMode=REQUIRED&serverTimezone=UTC",
    "FRONTEND_ORIGIN=https://<your-app>.vercel.app",
    "",
    "# 3. Frontend (Vercel Root Directory = frontend)",
    "VITE_API_BASE_URL=https://<your-api>.azurecontainerapps.io/api",
    "VITE_WS_URL=wss://<your-api>.azurecontainerapps.io/ws"
  ].join("\n"),
  local: [
    "# 1. Copy .env.example -> .env and set DB_PASSWORD + JWT_SECRET",
    "cp .env.example .env",
    "",
    "# 2. Start Backend (Spring Boot auto-imports .env)",
    "cd backend && mvn spring-boot:run",
    "",
    "# 3. Start Frontend (in another terminal)",
    "cd frontend && npm install && npm run dev"
  ].join("\n"),
  tests: [
    "# Backend unit tests + Testcontainers MySQL 8 integration suite",
    "cd backend && mvn test",
    "",
    "# Frontend production bundle check",
    "cd frontend && npm ci && npm run build"
  ].join("\n")
};

const FAQS = [
  {
    q: "How does SmartAttend prevent students from sharing QR photos on WhatsApp?",
    a: "Tokens rotate every 20 seconds (accepting only the current and immediate previous window), are locked to each student's single registered device hash, reject the same device marking two students, and can enforce room Haversine GPS geofencing."
  },
  {
    q: "Where are JWT access and refresh tokens stored on the frontend?",
    a: "Short-lived 15-minute access JWTs live in memory only (never localStorage). Opaque 7-day refresh tokens rotate on every refresh call and are stored SHA-256 hashed in MySQL so admins can revoke sessions instantly."
  },
  {
    q: "Can we run multiple admins without exposing a public admin signup route?",
    a: "Yes. Public signup only accepts STUDENT and FACULTY. The initial admin is seeded from environment variables on first startup, and existing admins can create additional admins from the Admin Users console."
  }
];

const NAV_LINKS = [
  { href: "#features", label: "Capabilities" },
  { href: "#portals", label: "Role Portals" },
  { href: "#pipeline", label: "Anti-Proxy Flow" },
  { href: "#audit-chain", label: "Audit Chain" },
  { href: "#deploy", label: "Deploy" }
];

export function LandingPage() {
  const { user, logout } = useAuth();
  const toast = useToast();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [deployKey, setDeployKey] = useState("cloud");
  const [openFaq, setOpenFaq] = useState(0);

  const dashboardRoute = user ? homeRouteFor(user) : "/login";

  const handleCopyDeploy = async () => {
    const text = DEPLOY_SNIPPETS[deployKey] || "";
    try {
      await navigator.clipboard.writeText(text);
      toast.success("Copied commands to clipboard");
    } catch {
      toast.info("Select and copy the commands manually");
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="sticky top-0 z-40 border-b border-slate-200 bg-slate-50/90 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-5">
          <a href="#top" className="inline-flex items-center gap-2.5 font-extrabold text-lg tracking-tight text-slate-900">
            <span className="grid h-9 w-9 place-items-center rounded-xl bg-blue-600 text-white shadow-sm">
              <ClipboardCheck className="h-5 w-5" aria-hidden="true" />
            </span>
            <span>SmartAttend</span>
          </a>

          <nav className="hidden md:flex items-center gap-1" aria-label="Primary">
            {NAV_LINKS.map((item) => (
              <a
                key={item.href}
                href={item.href}
                className="rounded-lg px-3 py-2 text-sm font-medium text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900"
              >
                {item.label}
              </a>
            ))}
          </nav>

          <div className="hidden md:flex items-center gap-2.5">
            {user ? (
              <>
                <Link
                  to={dashboardRoute}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-blue-700"
                >
                  Open Dashboard
                  <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>
                <button
                  type="button"
                  onClick={logout}
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  Sign out
                </button>
              </>
            ) : (
              <>
                <Link
                  to="/login"
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-100"
                >
                  Sign in
                </Link>
                <Link
                  to="/signup"
                  className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-blue-700"
                >
                  Create Account
                  <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>
              </>
            )}
          </div>

          <button
            type="button"
            onClick={() => setMobileOpen((o) => !o)}
            aria-expanded={mobileOpen}
            aria-controls="landing-mobile-drawer"
            aria-label="Toggle navigation menu"
            className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-slate-200 bg-white text-slate-800 md:hidden"
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>

        {mobileOpen && (
          <div id="landing-mobile-drawer" className="border-t border-slate-200 bg-white px-5 py-4 md:hidden">
            <div className="mb-3 flex flex-col gap-1">
              {NAV_LINKS.map((item) => (
                <a
                  key={item.href}
                  href={item.href}
                  onClick={() => setMobileOpen(false)}
                  className="rounded-lg px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
                >
                  {item.label}
                </a>
              ))}
            </div>
            <div className="flex flex-wrap gap-2">
              {user ? (
                <Link
                  to={dashboardRoute}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white"
                >
                  Open Dashboard
                </Link>
              ) : (
                <>
                  <Link
                    to="/login"
                    className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-800"
                  >
                    Sign in
                  </Link>
                  <Link
                    to="/signup"
                    className="rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white"
                  >
                    Create Account
                  </Link>
                </>
              )}
            </div>
          </div>
        )}
      </header>

      <main id="top">
        <section className="border-b border-slate-200 bg-gradient-to-br from-blue-50/70 via-slate-50 to-emerald-50/60 py-14 lg:py-20">
          <div className="mx-auto grid max-w-6xl grid-cols-1 items-center gap-10 px-5 lg:grid-cols-[1.03fr_0.97fr] lg:gap-12">
            <div>
              <div className="mb-4 flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border border-blue-200 bg-blue-50 px-3 py-1 text-xs font-semibold text-blue-700">
                  <span className="h-2 w-2 rounded-full bg-blue-600 animate-pulse" />
                  SIH25016 • Production Architecture
                </span>
                <span className="whitespace-nowrap rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-700">
                  Java 21 + React 18
                </span>
              </div>

              <h1 className="text-4xl font-extrabold tracking-tight text-slate-900 sm:text-5xl leading-[1.08]">
                Zero-Proxy College Attendance,{" "}
                <span className="bg-gradient-to-r from-blue-600 to-emerald-600 bg-clip-text text-transparent">
                  Verified in Real Time.
                </span>
              </h1>

              <p className="mt-4 max-w-xl text-base text-slate-600 sm:text-lg">
                SmartAttend pairs 20-second rotating HMAC-SHA256 QR codes, single-device
                cryptographic binding, Haversine classroom geofencing, STOMP WebSockets, and
                tamper-evident audit logs in one unified web application.
              </p>

              <div className="mt-7 flex flex-wrap gap-3">
                <Link
                  to={user ? dashboardRoute : "/login"}
                  className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-3 text-sm font-semibold text-white shadow-sm hover:bg-blue-700"
                >
                  {user ? "Go to My Portal" : "Sign in to SmartAttend"}
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
                {!user && (
                  <Link
                    to="/signup"
                    className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-5 py-3 text-sm font-semibold text-slate-800 shadow-sm hover:bg-slate-50"
                  >
                    Create Account
                  </Link>
                )}
                <a
                  href="#pipeline"
                  className="inline-flex items-center gap-2 rounded-xl px-4 py-3 text-sm font-semibold text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                >
                  Try Live Demo
                </a>
              </div>

              <div className="mt-8 grid max-w-lg grid-cols-3 gap-4 border-t border-slate-200 pt-5">
                <div>
                  <div className="text-xl font-extrabold text-slate-900">20s</div>
                  <div className="text-xs text-slate-500">HMAC QR &amp; OTP rotation</div>
                </div>
                <div>
                  <div className="text-xl font-extrabold text-slate-900">8 Checks</div>
                  <div className="text-xs text-slate-500">Anti-proxy validation</div>
                </div>
                <div>
                  <div className="text-xl font-extrabold text-slate-900">SHA-256</div>
                  <div className="text-xs text-slate-500">Immutable audit chain</div>
                </div>
              </div>
            </div>

            <HeroQrSimulator />
          </div>
        </section>

        <section id="features" className="border-b border-slate-200 bg-white py-16 lg:py-20">
          <div className="mx-auto max-w-6xl px-5">
            <div className="mb-10 max-w-2xl">
              <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
                Core Engineering
              </span>
              <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-slate-900">
                Built for Campus Scale and Zero Cheating
              </h2>
              <p className="mt-2 text-slate-600">
                Every rule is enforced server-side in Spring Boot with Flyway-managed MySQL 8
                triggers, in-memory access tokens, and deterministic state transitions.
              </p>
            </div>

            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
              {CAPABILITIES.map((item) => {
                const Icon = item.icon;
                return (
                  <article
                    key={item.title}
                    className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition-all hover:-translate-y-0.5 hover:border-slate-300 hover:shadow-md"
                  >
                    <div className="mb-4 grid h-10 w-10 place-items-center rounded-xl bg-blue-50 text-blue-600">
                      <Icon className="h-5 w-5" aria-hidden="true" />
                    </div>
                    <h3 className="text-base font-bold text-slate-900">{item.title}</h3>
                    <p className="mt-1.5 text-sm text-slate-600">{item.desc}</p>
                  </article>
                );
              })}
            </div>
          </div>
        </section>

        <section id="portals" className="py-16 lg:py-20">
          <div className="mx-auto max-w-6xl px-5">
            <div className="mb-8 max-w-2xl">
              <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
                Interactive Preview
              </span>
              <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-slate-900">
                Three Role-Dedicated Portals
              </h2>
              <p className="mt-2 text-slate-600">
                Explore live calculators and enforcement workflows built directly into the Student,
                Faculty, and Admin dashboards.
              </p>
            </div>

            <RolePortalsShowcase />
          </div>
        </section>

        <section id="pipeline" className="border-y border-slate-200 bg-white py-16 lg:py-20">
          <div className="mx-auto max-w-6xl px-5">
            <div className="mb-8 max-w-2xl">
              <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
                Server-Side Security
              </span>
              <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-slate-900">
                8-Step Anti-Proxy Validation Pipeline
              </h2>
              <p className="mt-2 text-slate-600">
                Every <code className="font-mono text-xs text-slate-800">POST /api/student/attendance/mark</code>{" "}
                request runs sequentially through rate limiting and 8 deterministic checks.
              </p>
            </div>

            <AntiProxyPipeline />
          </div>
        </section>

        <section id="audit-chain" className="bg-slate-950 py-16 text-slate-100 lg:py-20">
          <div className="mx-auto max-w-6xl px-5">
            <div className="mb-8 max-w-2xl">
              <span className="text-xs font-bold uppercase tracking-wider text-blue-400">
                Tamper-Evident Ledger
              </span>
              <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-white">
                Cryptographic Audit Hash Chain
              </h2>
              <p className="mt-2 text-slate-400">
                Every attendance mark, override, login, and setting change appends a chained
                SHA-256 record guarded by MySQL{" "}
                <code className="font-mono text-xs text-slate-300">BEFORE UPDATE/DELETE</code>{" "}
                triggers.
              </p>
            </div>

            <AuditChainVerifier />
          </div>
        </section>

        <section id="architecture" className="py-16 lg:py-20">
          <div className="mx-auto max-w-6xl px-5">
            <div className="mb-8 max-w-2xl">
              <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
                Technology Stack
              </span>
              <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-slate-900">
                Production Stack Without Shortcuts
              </h2>
              <p className="mt-2 text-slate-600">
                Strict Flyway schema validation, stateless JWT security, real-time STOMP
                messaging, and automated CI verification.
              </p>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              {STACK_CARDS.map((card) => (
                <div
                  key={card.title}
                  className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
                >
                  <span className="block text-[11px] font-bold uppercase tracking-wider text-blue-600">
                    {card.layer}
                  </span>
                  <strong className="mt-1 block text-base font-bold text-slate-900">
                    {card.title}
                  </strong>
                  <p className="mt-1 text-xs text-slate-600">{card.desc}</p>
                </div>
              ))}
            </div>
          </div>
        </section>

        <section id="deploy" className="border-y border-slate-200 bg-white py-16 lg:py-20">
          <div className="mx-auto max-w-6xl px-5">
            <div className="mb-8 max-w-2xl">
              <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
                Quick Start &amp; Go Live
              </span>
              <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-slate-900">
                Run Locally or Deploy Live in Minutes
              </h2>
              <p className="mt-2 text-slate-600">
                Switch modes below and copy the exact commands to run SmartAttend.
              </p>
            </div>

            <div className="overflow-hidden rounded-2xl border border-slate-800 bg-slate-950 text-slate-100 shadow-xl">
              <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-800 bg-slate-900 px-5 py-3.5">
                <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Deploy options">
                  {[
                    { id: "cloud", label: "Azure + Vercel" },
                    { id: "local", label: "Local Dev" },
                    { id: "tests", label: "Tests & Build" }
                  ].map((tab) => (
                    <button
                      key={tab.id}
                      type="button"
                      onClick={() => setDeployKey(tab.id)}
                      className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors ${
                        deployKey === tab.id
                          ? "border border-slate-700 bg-slate-800 text-white"
                          : "text-slate-400 hover:text-slate-200"
                      }`}
                    >
                      {tab.label}
                    </button>
                  ))}
                </div>
                <button
                  type="button"
                  onClick={handleCopyDeploy}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-semibold text-slate-200 hover:bg-slate-700"
                >
                  <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                  Copy Commands
                </button>
              </div>
              <pre className="overflow-x-auto p-5 font-mono text-xs leading-relaxed text-slate-200">
                {DEPLOY_SNIPPETS[deployKey]}
              </pre>
            </div>
          </div>
        </section>

        <section id="faq" className="py-16 lg:py-20">
          <div className="mx-auto max-w-6xl px-5">
            <div className="mb-8 max-w-2xl">
              <span className="text-xs font-bold uppercase tracking-wider text-blue-600">
                Questions
              </span>
              <h2 className="mt-2 text-3xl font-extrabold tracking-tight text-slate-900">
                Architecture &amp; Security FAQ
              </h2>
            </div>

            <div className="max-w-3xl space-y-3">
              {FAQS.map((item, idx) => {
                const isOpen = openFaq === idx;
                return (
                  <div
                    key={item.q}
                    className="overflow-hidden rounded-2xl border border-slate-200 bg-white"
                  >
                    <button
                      type="button"
                      aria-expanded={isOpen}
                      onClick={() => setOpenFaq(isOpen ? -1 : idx)}
                      className="flex w-full items-center justify-between gap-4 px-5 py-4 text-left text-sm font-semibold text-slate-900"
                    >
                      <span>{item.q}</span>
                      <ChevronDown
                        className={`h-4 w-4 shrink-0 text-slate-500 transition-transform ${
                          isOpen ? "rotate-180" : ""
                        }`}
                        aria-hidden="true"
                      />
                    </button>
                    {isOpen && (
                      <div className="px-5 pb-4 text-sm text-slate-600">{item.a}</div>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        </section>
      </main>

      <footer className="border-t border-slate-200 bg-white py-9 text-sm text-slate-500">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-5">
          <div>
            <strong className="text-slate-800">SmartAttend</strong> (SIH25016) — Production
            College Attendance System
          </div>
          <div className="flex flex-wrap gap-5">
            <a href="#features" className="hover:text-slate-900">
              Capabilities
            </a>
            <a href="#portals" className="hover:text-slate-900">
              Role Portals
            </a>
            <a href="#pipeline" className="hover:text-slate-900">
              Anti-Proxy Flow
            </a>
            <a href="#audit-chain" className="hover:text-slate-900">
              Audit Chain
            </a>
            <Link to="/login" className="hover:text-slate-900">
              Sign in
            </Link>
            <Link to="/signup" className="hover:text-slate-900">
              Sign up
            </Link>
            <a
              href="https://github.com/SCChintha/SmartAttendance-SIH25016"
              target="_blank"
              rel="noopener noreferrer"
              className="hover:text-slate-900"
            >
              GitHub
            </a>
          </div>
        </div>
      </footer>
    </div>
  );
}
