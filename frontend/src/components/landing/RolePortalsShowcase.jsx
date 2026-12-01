import { useState } from "react";
import { Check } from "lucide-react";
import { useToast } from "../ToastProvider";

const ROLE_TABS = [
  { id: "student", label: "Student Portal" },
  { id: "faculty", label: "Faculty Console" },
  { id: "admin", label: "Admin Governance" }
];

export function RolePortalsShowcase() {
  const toast = useToast();
  const [activeTab, setActiveTab] = useState("student");

  // Student 75% shortage recovery calculator
  const [attended, setAttended] = useState(13);
  const [conducted, setConducted] = useState(20);
  const percentage = (attended / conducted) * 100;
  const classesNeeded = Math.max(0, Math.ceil((0.75 * conducted - attended) / 0.25));
  const isShortage = percentage < 75;

  // Faculty manual override state
  const [overrideStatus, setOverrideStatus] = useState("ABSENT");
  const [overrideReason, setOverrideReason] = useState("Hackathon duty letter verified by HOD");

  // Admin mapping queue state
  const [mappingStatus, setMappingStatus] = useState("PENDING");

  const handleConductedChange = (nextVal) => {
    const val = Math.max(1, Number(nextVal));
    setConducted(val);
    if (attended > val) setAttended(val);
  };

  const handleApplyOverride = () => {
    if (overrideReason.trim().length < 10) {
      toast.error("Override reason must be at least 10 characters");
      return;
    }
    setOverrideStatus("EXCUSED");
    toast.success("Override saved & appended to audit_logs");
  };

  return (
    <div>
      <div
        className="mb-6 inline-flex flex-wrap gap-1.5 rounded-xl border border-slate-200 bg-slate-100 p-1.5"
        role="tablist"
        aria-label="Role Portals"
      >
        {ROLE_TABS.map((tab) => {
          const selected = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              role="tab"
              aria-selected={selected}
              onClick={() => setActiveTab(tab.id)}
              className={`rounded-lg px-4 py-2 text-sm font-semibold transition-all ${
                selected
                  ? "bg-white text-slate-900 shadow-sm"
                  : "text-slate-600 hover:text-slate-900"
              }`}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {activeTab === "student" && (
        <div className="grid grid-cols-1 lg:grid-cols-[0.95fr_1.05fr] gap-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-md">
          <div>
            <span className="inline-block rounded-full border border-blue-200 bg-blue-50 px-3 py-0.5 text-xs font-semibold text-blue-700">
              STUDENT WORKSPACE
            </span>
            <h3 className="mt-3 text-xl font-bold text-slate-900">
              Live Shortage Forecasting &amp; Fast Check-In
            </h3>
            <p className="mt-2 text-sm text-slate-600">
              Students scan the rotating QR or type the 6-digit window code, track per-subject
              percentages, and receive automated low-attendance or streak alerts.
            </p>
            <ul className="mt-4 space-y-2.5 text-sm text-slate-600">
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>
                  <code className="font-mono text-xs text-slate-800">LATE</code> counts as attended
                  while tracking punctuality separately.
                </span>
              </li>
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>
                  <code className="font-mono text-xs text-slate-800">EXCUSED</code> and{" "}
                  <code className="font-mono text-xs text-slate-800">CANCELLED</code> sessions are
                  excluded from conducted totals.
                </span>
              </li>
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>
                  Exact recovery target computed via{" "}
                  <code className="font-mono text-xs text-slate-800">
                    ceil((t·N − A) / (1 − t))
                  </code>
                  .
                </span>
              </li>
            </ul>
          </div>

          <div className="rounded-xl border border-slate-200 bg-slate-50 p-5">
            <div className="mb-4 flex items-center justify-between gap-2">
              <h4 className="text-sm font-bold text-slate-900">
                75% Shortage &amp; Recovery Calculator
              </h4>
              <span
                className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                  isShortage
                    ? "border-rose-200 bg-rose-50 text-rose-700"
                    : "border-emerald-200 bg-emerald-50 text-emerald-700"
                }`}
              >
                {isShortage ? "SHORTAGE (< 75%)" : "SAFE (>= 75%)"}
              </span>
            </div>

            <div className="space-y-4">
              <div>
                <div className="mb-1.5 flex justify-between text-xs font-semibold text-slate-700">
                  <label htmlFor="calc-attended">Attended Classes (PRESENT + LATE)</label>
                  <span className="font-mono">{attended}</span>
                </div>
                <input
                  id="calc-attended"
                  type="range"
                  min={0}
                  max={conducted}
                  value={attended}
                  onChange={(e) => setAttended(Number(e.target.value))}
                  className="w-full accent-blue-600 cursor-pointer"
                />
              </div>

              <div>
                <div className="mb-1.5 flex justify-between text-xs font-semibold text-slate-700">
                  <label htmlFor="calc-conducted">Conducted Sessions</label>
                  <span className="font-mono">{conducted}</span>
                </div>
                <input
                  id="calc-conducted"
                  type="range"
                  min={1}
                  max={40}
                  value={conducted}
                  onChange={(e) => handleConductedChange(e.target.value)}
                  className="w-full accent-blue-600 cursor-pointer"
                />
              </div>
            </div>

            <div className="mt-4 grid grid-cols-2 gap-3">
              <div className="rounded-xl border border-slate-200 bg-white p-3">
                <span className="block text-xs text-slate-500">Current Attendance</span>
                <strong className="font-mono text-xl font-extrabold text-slate-900">
                  {percentage.toFixed(2)}%
                </strong>
              </div>
              <div className="rounded-xl border border-slate-200 bg-white p-3">
                <span className="block text-xs text-slate-500">Classes Needed for 75%</span>
                <strong className="font-mono text-xl font-extrabold text-slate-900">
                  {classesNeeded}
                </strong>
              </div>
            </div>
          </div>
        </div>
      )}

      {activeTab === "faculty" && (
        <div className="grid grid-cols-1 lg:grid-cols-[0.95fr_1.05fr] gap-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-md">
          <div>
            <span className="inline-block rounded-full border border-emerald-200 bg-emerald-50 px-3 py-0.5 text-xs font-semibold text-emerald-700">
              FACULTY WORKSPACE
            </span>
            <h3 className="mt-3 text-xl font-bold text-slate-900">
              Project Rotating QR &amp; Audit-Logged Overrides
            </h3>
            <p className="mt-2 text-sm text-slate-600">
              Faculty open sessions within{" "}
              <code className="font-mono text-xs text-slate-800">[start_time − 10m, end_time]</code>
              , watch live STOMP scans, and record audited manual overrides.
            </p>
            <ul className="mt-4 space-y-2.5 text-sm text-slate-600">
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>Only Admin-approved subject offerings can run sessions.</span>
              </li>
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>Closing a session auto-marks unrecorded students absent and recomputes alerts.</span>
              </li>
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>Overrides enforce a 10+ char reason and log old → new status.</span>
              </li>
            </ul>
          </div>

          <div className="rounded-xl border border-slate-200 bg-slate-50 p-5">
            <div className="mb-3 flex items-center justify-between gap-2">
              <h4 className="text-sm font-bold text-slate-900">
                Manual Override Guard (Min 10 Chars)
              </h4>
              <span className="rounded-full border border-blue-200 bg-blue-50 px-2.5 py-0.5 text-xs font-semibold text-blue-700">
                OWNED OFFERING
              </span>
            </div>

            <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-100 text-[11px] uppercase tracking-wider text-slate-500">
                  <tr>
                    <th className="px-3 py-2">Roll No.</th>
                    <th className="px-3 py-2">Student</th>
                    <th className="px-3 py-2">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  <tr>
                    <td className="px-3 py-2.5 font-mono">23CS001</td>
                    <td className="px-3 py-2.5">Ananya Deshmukh</td>
                    <td className="px-3 py-2.5">
                      <span className="rounded-full border border-emerald-200 bg-emerald-50 px-2 py-0.5 font-semibold text-emerald-700">
                        PRESENT
                      </span>
                    </td>
                  </tr>
                  <tr>
                    <td className="px-3 py-2.5 font-mono">23CS007</td>
                    <td className="px-3 py-2.5">Siddharth Rao</td>
                    <td className="px-3 py-2.5">
                      <span
                        className={`rounded-full border px-2 py-0.5 font-semibold ${
                          overrideStatus === "EXCUSED"
                            ? "border-blue-200 bg-blue-50 text-blue-700"
                            : "border-rose-200 bg-rose-50 text-rose-700"
                        }`}
                      >
                        {overrideStatus}
                      </span>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div className="mt-3 space-y-2">
              <label htmlFor="override-reason" className="block text-xs font-semibold text-slate-700">
                Override reason for 23CS007
              </label>
              <input
                id="override-reason"
                type="text"
                value={overrideReason}
                onChange={(e) => setOverrideReason(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
              />
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={handleApplyOverride}
                  className="rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
                >
                  Set EXCUSED &amp; Audit
                </button>
                <button
                  type="button"
                  onClick={() => setOverrideStatus("ABSENT")}
                  className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Reset ABSENT
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {activeTab === "admin" && (
        <div className="grid grid-cols-1 lg:grid-cols-[0.95fr_1.05fr] gap-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-md">
          <div>
            <span className="inline-block rounded-full border border-amber-200 bg-amber-50 px-3 py-0.5 text-xs font-semibold text-amber-700">
              ADMIN CONTROL PLANE
            </span>
            <h3 className="mt-3 text-xl font-bold text-slate-900">
              Timetable Conflict Guards &amp; Governance
            </h3>
            <p className="mt-2 text-sm text-slate-600">
              Admins approve faculty course mappings, reset registered student devices, run bulk CSV
              imports, configure thresholds, and verify audit log integrity.
            </p>
            <ul className="mt-4 space-y-2.5 text-sm text-slate-600">
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>Rejects same-room, same-faculty, or same-section timetable overlaps.</span>
              </li>
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>Public admin signup is blocked; additional admins are created inside Admin Users.</span>
              </li>
              <li className="flex items-start gap-2">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
                <span>Disabling a user immediately revokes all active refresh tokens.</span>
              </li>
            </ul>
          </div>

          <div className="rounded-xl border border-slate-200 bg-slate-50 p-5">
            <div className="mb-3 flex items-center justify-between gap-2">
              <h4 className="text-sm font-bold text-slate-900">Faculty Mapping Approval Queue</h4>
              <span
                className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                  mappingStatus === "APPROVED"
                    ? "border-emerald-200 bg-emerald-50 text-emerald-700"
                    : mappingStatus === "REJECTED"
                    ? "border-rose-200 bg-rose-50 text-rose-700"
                    : "border-amber-200 bg-amber-50 text-amber-700"
                }`}
              >
                {mappingStatus}
              </span>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-4">
              <p className="text-sm font-bold text-slate-900">Dr. Ananya Rao (EMP1001)</p>
              <p className="mt-1 text-xs text-slate-600">
                Requested Offering:{" "}
                <strong className="text-slate-900">CS301 — Data Structures (CSE-A, 2026-27 ODD)</strong>
              </p>
              <div className="mt-3 flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setMappingStatus("APPROVED");
                    toast.success("Mapping approved — faculty can now run CS301 sessions");
                  }}
                  className="rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
                >
                  Approve Mapping
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setMappingStatus("REJECTED");
                    toast.info("Mapping rejected and audited");
                  }}
                  className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Reject
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
