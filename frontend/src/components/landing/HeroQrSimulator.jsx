import { useEffect, useMemo, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { RefreshCw, ShieldAlert, UserCheck } from "lucide-react";
import { sha256Hex } from "../../utils/sha256";
import { useToast } from "../ToastProvider";

const SAMPLE_STUDENTS = [
  { roll: "23CS015", name: "Meera Nair", dist: "14m", method: "QR" },
  { roll: "23CS018", name: "Karthik Reddy", dist: "22m", method: "6-Digit Code" },
  { roll: "23CS021", name: "Divya Verma", dist: "9m", method: "QR" },
  { roll: "23CS024", name: "Rohan Das", dist: "31m", method: "QR" }
];

const INITIAL_FEED = [
  {
    id: "init-1",
    title: "23CS004 — Riya Sharma",
    sub: "QR • Device OK • 18m from Room-101",
    status: "PRESENT"
  },
  {
    id: "init-2",
    title: "23CS009 — Aarav Patel",
    sub: "6-Digit Code • Marked +12m",
    status: "LATE"
  },
  {
    id: "init-3",
    title: "23CS012 — Unrecognized Device",
    sub: "Blocked • DEVICE_FLAGGED",
    status: "BLOCKED"
  }
];

const STATUS_BADGE = {
  PRESENT: "bg-emerald-50 text-emerald-700 border-emerald-200",
  LATE: "bg-amber-50 text-amber-700 border-amber-200",
  BLOCKED: "bg-rose-50 text-rose-700 border-rose-200"
};

export function HeroQrSimulator() {
  const toast = useToast();
  const [epochSec, setEpochSec] = useState(() => Math.floor(Date.now() / 1000));
  const [windowOffset, setWindowOffset] = useState(0);
  const [presentCount, setPresentCount] = useState(14);
  const [lateCount] = useState(2);
  const [blockedCount, setBlockedCount] = useState(1);
  const [sampleIdx, setSampleIdx] = useState(0);
  const [feed, setFeed] = useState(INITIAL_FEED);

  useEffect(() => {
    const id = window.setInterval(() => {
      setEpochSec(Math.floor(Date.now() / 1000));
    }, 1000);
    return () => window.clearInterval(id);
  }, []);

  const currentWindow = Math.floor(epochSec / 20) + windowOffset;
  const remaining = 20 - (epochSec % 20);

  const { otp, qrValue } = useMemo(() => {
    const digest = sha256Hex(`session:104|win:${currentWindow}|preview`);
    const numeric = (parseInt(digest.slice(0, 8), 16) % 900000) + 100000;
    const payload = `104.${currentWindow}.${digest.slice(0, 24)}`;
    return { otp: String(numeric), qrValue: payload };
  }, [currentWindow]);

  const handleSimulateScan = () => {
    const next = SAMPLE_STUDENTS[sampleIdx % SAMPLE_STUDENTS.length];
    setSampleIdx((i) => i + 1);
    setPresentCount((c) => c + 1);
    setFeed((prev) => [
      {
        id: `scan-${Date.now()}-${sampleIdx}`,
        title: `${next.roll} — ${next.name}`,
        sub: `${next.method} • Device OK • ${next.dist} from Room-101`,
        status: "PRESENT"
      },
      ...prev.slice(0, 4)
    ]);
    toast.success(`STOMP broadcast: ${next.roll} marked PRESENT`);
  };

  const handleSimulateProxy = () => {
    setBlockedCount((c) => c + 1);
    setFeed((prev) => [
      {
        id: `proxy-${Date.now()}`,
        title: "23CS029 — Shared Device Detected",
        sub: "HTTP 403 • PROXY_SUSPECTED logged to audit chain",
        status: "BLOCKED"
      },
      ...prev.slice(0, 4)
    ]);
    toast.error("Anti-proxy blocked duplicate device attempt");
  };

  const handleRotateNow = () => {
    setWindowOffset((o) => o + 1);
    toast.info("Rotated QR token and 6-digit OTP");
  };

  return (
    <div
      className="rounded-2xl border border-slate-200 bg-white shadow-xl overflow-hidden"
      aria-label="Interactive Live Session Simulator"
    >
      <div className="flex items-center justify-between gap-3 bg-slate-900 px-5 py-3.5 text-slate-200">
        <div className="min-w-0">
          <p className="truncate text-sm font-semibold text-white">
            CS301 — Data Structures &amp; Algorithms
          </p>
          <p className="truncate text-xs text-slate-400">
            Section CSE-A • Room-101 • STOMP /ws Connected
          </p>
        </div>
        <span className="inline-flex shrink-0 items-center gap-1.5 rounded-full border border-emerald-300 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
          <span className="h-2 w-2 rounded-full bg-emerald-600 animate-pulse" />
          OPEN
        </span>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-[204px_1fr] gap-4 p-5">
        <div className="flex flex-col items-center justify-center rounded-xl border border-slate-200 bg-white p-3.5">
          <div className="rounded-lg border border-slate-200 bg-white p-2">
            <QRCodeSVG value={qrValue} size={136} level="M" />
          </div>
          <div
            className="mt-2.5 rounded-lg bg-slate-100 px-3 py-1 font-mono text-lg font-bold tracking-[0.18em] text-slate-900"
            data-testid="hero-otp"
          >
            {otp}
          </div>
          <div className="mt-2.5 w-full">
            <div className="mb-1 flex items-center justify-between gap-2 whitespace-nowrap text-[11px] text-slate-500">
              <span>
                Window <strong className="font-mono text-slate-700">#{currentWindow % 10000}</strong>
              </span>
              <span>
                Rotates in <strong className="font-mono text-slate-700">{remaining}s</strong>
              </span>
            </div>
            <div className="h-1.5 w-full overflow-hidden rounded-full bg-slate-100">
              <div
                className="h-full rounded-full bg-gradient-to-r from-blue-600 to-emerald-600 transition-all duration-300"
                style={{ width: `${(remaining / 20) * 100}%` }}
              />
            </div>
          </div>
        </div>

        <div className="flex min-w-0 flex-col justify-between gap-3">
          <div className="grid grid-cols-3 gap-2">
            <div className="rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-2">
              <strong className="block text-base font-bold text-slate-900" data-testid="sim-present">
                {presentCount}
              </strong>
              <span className="text-[11px] text-slate-500">Present</span>
            </div>
            <div className="rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-2">
              <strong className="block text-base font-bold text-slate-900">{lateCount}</strong>
              <span className="text-[11px] text-slate-500">Late</span>
            </div>
            <div className="rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-2">
              <strong className="block text-base font-bold text-slate-900" data-testid="sim-flagged">
                {blockedCount}
              </strong>
              <span className="text-[11px] text-slate-500">Flagged</span>
            </div>
          </div>

          <ul className="max-h-40 space-y-2 overflow-y-auto pr-0.5" aria-live="polite">
            {feed.map((item) => (
              <li
                key={item.id}
                className="flex items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-2.5 py-2 text-xs"
              >
                <div className="min-w-0">
                  <p className="truncate font-semibold text-slate-900">{item.title}</p>
                  <p className="truncate text-[11px] text-slate-500">{item.sub}</p>
                </div>
                <span
                  className={`shrink-0 rounded-full border px-2 py-0.5 text-[10px] font-semibold ${
                    STATUS_BADGE[item.status]
                  }`}
                >
                  {item.status}
                </span>
              </li>
            ))}
          </ul>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={handleSimulateScan}
              className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
            >
              <UserCheck className="h-3.5 w-3.5" aria-hidden="true" />
              Simulate Scan
            </button>
            <button
              type="button"
              onClick={handleSimulateProxy}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <ShieldAlert className="h-3.5 w-3.5 text-rose-600" aria-hidden="true" />
              Test Proxy Block
            </button>
            <button
              type="button"
              onClick={handleRotateNow}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
              Rotate QR
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
