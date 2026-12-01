import { useState } from "react";

const PIPELINE_STEPS = [
  { num: 1, title: "Session Window", desc: "status = OPEN and now <= closes_at" },
  { num: 2, title: "Active Enrollment", desc: "Student & enrollment both ACTIVE" },
  { num: 3, title: "Duplicate Check", desc: "No existing record for (session, student)" },
  { num: 4, title: "Rotating HMAC Token", desc: "Current or previous 20s window matches" },
  { num: 5, title: "Device Binding", desc: "Matches student's single ACTIVE device hash" },
  { num: 6, title: "Proxy Detection", desc: "Device not used by another student in session" },
  { num: 7, title: "Haversine Geofence", desc: "Classroom distance <= room radius (120m)" },
  { num: 8, title: "Status Assignment", desc: "PRESENT within 10m; LATE afterwards" }
];

const SCENARIOS = [
  {
    key: "valid",
    label: "Valid Classroom Scan",
    failAt: 0,
    late: false,
    tone: "emerald",
    code: "201 PRESENT",
    title: "HTTP 201 Created — Marked PRESENT",
    desc: "All 8 checks passed (18m from Room-101, +3m after open). Broadcast to faculty over /ws."
  },
  {
    key: "late",
    label: "Marked After 10m (LATE)",
    failAt: 0,
    late: true,
    tone: "amber",
    code: "201 LATE",
    title: "HTTP 201 Created — Marked LATE",
    desc: "Checks 1-7 passed; marked 12 minutes after opened_at, classified as LATE (counts as attended)."
  },
  {
    key: "expired",
    label: "Expired QR Token",
    failAt: 4,
    late: false,
    tone: "rose",
    code: "400 INVALID_TOKEN",
    title: "HTTP 400 Bad Request — INVALID_OR_EXPIRED_TOKEN",
    desc: "Submitted QR/OTP belongs to window t-2 or older. Constant-time HMAC verification rejected it."
  },
  {
    key: "device",
    label: "Wrong Student Device",
    failAt: 5,
    late: false,
    tone: "rose",
    code: "403 DEVICE_FLAGGED",
    title: "HTTP 403 Forbidden — DEVICE_FLAGGED",
    desc: "Device SHA-256 hash differs from registered device. Audited; requires Admin device reset."
  },
  {
    key: "proxy",
    label: "Friend's Phone (Proxy)",
    failAt: 6,
    late: false,
    tone: "rose",
    code: "403 PROXY_SUSPECTED",
    title: "HTTP 403 Forbidden — PROXY_SUSPECTED",
    desc: "Same device_hash already marked another student in this session. Blocked & logged as SUSPECTED_PROXY."
  },
  {
    key: "geofence",
    label: "Outside Geofence (145m)",
    failAt: 7,
    late: false,
    tone: "rose",
    code: "403 GEO_FAIL",
    title: "HTTP 403 Forbidden — GEO_FAIL (145m > 120m)",
    desc: "Haversine distance exceeded Room-101 radius of 120m. Audited with distance metadata."
  }
];

const OUTCOME_BADGE = {
  emerald: "border-emerald-200 bg-emerald-50 text-emerald-700",
  amber: "border-amber-200 bg-amber-50 text-amber-700",
  rose: "border-rose-200 bg-rose-50 text-rose-700"
};

export function AntiProxyPipeline() {
  const [scenarioKey, setScenarioKey] = useState("valid");
  const current = SCENARIOS.find((s) => s.key === scenarioKey) || SCENARIOS[0];

  return (
    <div>
      <div className="mb-5 flex flex-wrap gap-2" role="group" aria-label="Validation test scenarios">
        {SCENARIOS.map((sc) => {
          const active = sc.key === scenarioKey;
          return (
            <button
              key={sc.key}
              type="button"
              onClick={() => setScenarioKey(sc.key)}
              className={`rounded-full border px-3.5 py-1.5 text-xs font-semibold transition-colors ${
                active
                  ? "border-blue-600 bg-blue-600 text-white"
                  : "border-slate-300 bg-white text-slate-700 hover:bg-slate-50"
              }`}
            >
              {sc.label}
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        {PIPELINE_STEPS.map((st) => {
          let cardCls = "border-emerald-200 bg-emerald-50/70";
          let badgeText = "PASS";
          let badgeCls = "border-emerald-200 bg-emerald-50 text-emerald-700";

          if (current.failAt > 0) {
            if (st.num === current.failAt) {
              cardCls = "border-rose-300 bg-rose-50";
              badgeText = "BLOCKED";
              badgeCls = "border-rose-200 bg-rose-100 text-rose-700";
            } else if (st.num > current.failAt) {
              cardCls = "border-slate-200 bg-white opacity-55";
              badgeText = "SKIPPED";
              badgeCls = "border-slate-200 bg-slate-100 text-slate-600";
            }
          } else if (current.late && st.num === 8) {
            badgeText = "LATE";
            badgeCls = "border-amber-200 bg-amber-50 text-amber-700";
          }

          return (
            <div
              key={st.num}
              className={`rounded-xl border p-4 transition-colors ${cardCls}`}
            >
              <div className="mb-1.5 flex items-center justify-between text-[11px] font-bold text-slate-500">
                <span>STEP {st.num}</span>
                <span className={`rounded-full border px-2 py-0.5 text-[10px] ${badgeCls}`}>
                  {badgeText}
                </span>
              </div>
              <h4 className="text-sm font-bold text-slate-900">{st.title}</h4>
              <p className="mt-1 text-xs text-slate-600">{st.desc}</p>
            </div>
          );
        })}
      </div>

      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white px-5 py-4">
        <div>
          <strong className="block text-sm text-slate-900">{current.title}</strong>
          <p className="text-xs text-slate-600">{current.desc}</p>
        </div>
        <span
          className={`rounded-full border px-3 py-1 font-mono text-xs font-semibold ${
            OUTCOME_BADGE[current.tone]
          }`}
        >
          {current.code}
        </span>
      </div>
    </div>
  );
}
