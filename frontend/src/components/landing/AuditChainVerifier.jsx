import { useState } from "react";
import { sha256Hex } from "../../utils/sha256";
import { useToast } from "../ToastProvider";

const GENESIS_HASH = "0".repeat(64);

function buildValidRecords() {
  const r1 = {
    seq: 1,
    actor: "1",
    action: "ADMIN_SEEDED",
    entity: "USER:1",
    details: '{"email":"admin@smartattend.edu"}',
    occurredAt: "2026-12-01T04:00:00.000Z",
    prevHash: GENESIS_HASH
  };
  r1.recordHash = sha256Hex(
    r1.prevHash + r1.seq + r1.actor + r1.action + r1.entity + r1.details + r1.occurredAt
  );

  const r2 = {
    seq: 2,
    actor: "4",
    action: "SESSION_OPENED",
    entity: "SESSION:104",
    details: '{"offeringId":12,"sessionDate":"2026-12-01"}',
    occurredAt: "2026-12-01T04:30:05.120Z",
    prevHash: r1.recordHash
  };
  r2.recordHash = sha256Hex(
    r2.prevHash + r2.seq + r2.actor + r2.action + r2.entity + r2.details + r2.occurredAt
  );

  const r3 = {
    seq: 3,
    actor: "11",
    action: "ATTENDANCE_MARKED",
    entity: "SESSION:104",
    details: '{"method":"QR","status":"PRESENT"}',
    occurredAt: "2026-12-01T04:31:18.410Z",
    prevHash: r2.recordHash
  };
  r3.recordHash = sha256Hex(
    r3.prevHash + r3.seq + r3.actor + r3.action + r3.entity + r3.details + r3.occurredAt
  );

  return [r1, r2, r3];
}

function evaluateChain(records) {
  let expectedPrev = GENESIS_HASH;
  for (const rec of records) {
    const recomputed = sha256Hex(
      rec.prevHash + rec.seq + rec.actor + rec.action + rec.entity + rec.details + rec.occurredAt
    );
    if (rec.prevHash !== expectedPrev || recomputed !== rec.recordHash) {
      return rec.seq;
    }
    expectedPrev = rec.recordHash;
  }
  return null;
}

export function AuditChainVerifier() {
  const toast = useToast();
  const [records, setRecords] = useState(() => buildValidRecords());
  const [brokenSeq, setBrokenSeq] = useState(null);
  const [verified, setVerified] = useState(true);

  const handleTamper = () => {
    setRecords((prev) =>
      prev.map((rec) =>
        rec.seq === 2
          ? { ...rec, details: '{"offeringId":99,"sessionDate":"2026-12-01","tampered":true}' }
          : rec
      )
    );
    setVerified(null);
    setBrokenSeq(null);
    toast.info("Modified Record #2 details_json — click Run Verify Chain");
  };

  const handleVerify = () => {
    const broken = evaluateChain(records);
    setBrokenSeq(broken);
    setVerified(broken === null);
    if (broken === null) {
      toast.success("Audit chain verified intact across 3 records");
    } else {
      toast.error(`Tampering detected at sequence_no=${broken}`);
    }
  };

  const handleRestore = () => {
    setRecords(buildValidRecords());
    setBrokenSeq(null);
    setVerified(true);
    toast.success("Restored valid SHA-256 chain");
  };

  return (
    <div>
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
        <p className="text-xs text-slate-300">
          Formula:{" "}
          <code className="font-mono text-blue-300">
            SHA-256(prev_hash + seq + actor + action + entity + canonical_json + occurred_at)
          </code>
        </p>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={handleTamper}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-semibold text-slate-200 hover:bg-slate-700"
          >
            Tamper Record #2
          </button>
          <button
            type="button"
            onClick={handleVerify}
            className="rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
          >
            Run Verify Chain
          </button>
          <button
            type="button"
            onClick={handleRestore}
            className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-semibold text-slate-200 hover:bg-slate-700"
          >
            Restore Valid Chain
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {records.map((rec) => {
          const isBroken = brokenSeq !== null && rec.seq >= brokenSeq;
          const borderCls = isBroken
            ? "border-rose-400 bg-rose-950/35"
            : verified === true
            ? "border-emerald-500/60 bg-slate-900"
            : "border-slate-700 bg-slate-900";

          return (
            <div key={rec.seq} className={`rounded-2xl border p-4 transition-colors ${borderCls}`}>
              <div className="mb-2.5 flex items-center justify-between gap-2">
                <strong className="font-mono text-xs text-white">{rec.action}</strong>
                {isBroken ? (
                  <span className="rounded-full border border-rose-400/40 bg-rose-500/20 px-2.5 py-0.5 text-[10px] font-semibold text-rose-300">
                    {rec.seq === brokenSeq ? "HASH MISMATCH" : "CHAIN INVALID"}
                  </span>
                ) : (
                  <span className="rounded-full border border-emerald-400/40 bg-emerald-500/20 px-2.5 py-0.5 text-[10px] font-semibold text-emerald-300">
                    SEQ #{rec.seq}
                  </span>
                )}
              </div>
              <pre className="overflow-x-auto rounded-lg border border-slate-800 bg-slate-950 px-2.5 py-2 font-mono text-[11px] text-slate-200">
                {rec.details}
              </pre>
              <div className="mt-2.5 font-mono text-[11px] text-slate-400 break-all">
                <span className="block text-[10px] uppercase tracking-wider text-slate-500">
                  prev_hash
                </span>
                {rec.prevHash.slice(0, 26)}...
              </div>
              <div className="mt-2 font-mono text-[11px] text-slate-400 break-all">
                <span className="block text-[10px] uppercase tracking-wider text-slate-500">
                  record_hash
                </span>
                {rec.recordHash.slice(0, 26)}...
              </div>
            </div>
          );
        })}
      </div>

      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-700 bg-slate-900 px-4 py-3.5 text-sm">
        <div>
          <strong className="block text-white">
            {brokenSeq !== null
              ? `Tampering Detected at sequence_no=${brokenSeq}`
              : verified
              ? "Chain Integrity Verified"
              : "Verification Pending — Click Run Verify Chain"}
          </strong>
          <p className="text-xs text-slate-400">
            {brokenSeq !== null
              ? "Recomputed SHA-256 differs from stored record_hash — downstream chain invalidated."
              : "GET /api/admin/audit/verify returned valid: true across 3 records."}
          </p>
        </div>
        <span
          className={`rounded-full border px-3 py-1 font-mono text-xs font-semibold ${
            brokenSeq !== null
              ? "border-rose-400/40 bg-rose-500/20 text-rose-300"
              : "border-emerald-400/40 bg-emerald-500/20 text-emerald-300"
          }`}
        >
          {brokenSeq !== null ? `BROKEN AT #${brokenSeq}` : "VALID: TRUE"}
        </span>
      </div>
    </div>
  );
}
