import { useCallback, useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { QRCodeSVG } from "qrcode.react";
import { ArrowLeft, Edit3, Radio, Square } from "lucide-react";
import { facultyApi } from "../../api/endpoints";
import { useSessionSocket } from "../../hooks/useSessionSocket";
import { DataTable } from "../../components/DataTable";
import { useToast } from "../../components/ToastProvider";
import { extractApiError, formatDateTime, formatTime } from "../../utils/format";

export function SessionControlPage() {
  const { id } = useParams();
  const sessionId = Number(id);
  const toast = useToast();
  const queryClient = useQueryClient();

  const todayQuery = useQuery({ queryKey: ["faculty", "today"], queryFn: facultyApi.today });
  const session = (todayQuery.data || []).find((s) => s.id === sessionId);
  const isOpen = session?.status === "OPEN";

  const qrQuery = useQuery({
    queryKey: ["faculty", "qr", sessionId],
    queryFn: () => facultyApi.getQr(sessionId),
    enabled: isOpen,
    refetchInterval: 5000
  });

  const recordsQuery = useQuery({
    queryKey: ["faculty", "records", sessionId],
    queryFn: () => facultyApi.sessionRecords(sessionId)
  });

  const [countdown, setCountdown] = useState(0);
  const [liveCount, setLiveCount] = useState(null);
  const [overrideTarget, setOverrideTarget] = useState(null);
  const [overrideStatus, setOverrideStatus] = useState("PRESENT");
  const [overrideReason, setOverrideReason] = useState("");

  useEffect(() => {
    if (!qrQuery.data) return;
    setCountdown(qrQuery.data.secondsRemaining);
    const timer = setInterval(() => {
      setCountdown((prev) => {
        if (prev <= 1) {
          qrQuery.refetch();
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => clearInterval(timer);
  }, [qrQuery.data?.windowIndex, qrQuery.data?.secondsRemaining]);

  const handleSocketEvent = useCallback(
    (evt) => {
      setLiveCount({ present: evt.presentCount, total: evt.total });
      queryClient.invalidateQueries({ queryKey: ["faculty", "records", sessionId] });
      toast.info(`${evt.rollNo} (${evt.name}) → ${evt.status}`);
    },
    [queryClient, sessionId, toast]
  );

  const wsConnected = useSessionSocket(sessionId, isOpen, handleSocketEvent);

  const closeMut = useMutation({
    mutationFn: () => facultyApi.closeSession(sessionId),
    onSuccess: () => {
      toast.success("Session closed");
      queryClient.invalidateQueries({ queryKey: ["faculty"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const overrideMut = useMutation({
    mutationFn: ({ studentId, payload }) => facultyApi.overrideRecord(sessionId, studentId, payload),
    onSuccess: () => {
      toast.success("Attendance record overridden");
      setOverrideTarget(null);
      setOverrideReason("");
      queryClient.invalidateQueries({ queryKey: ["faculty", "records", sessionId] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const records = recordsQuery.data || [];
  const presentTotal = liveCount
    ? `${liveCount.present} / ${liveCount.total}`
    : `${records.filter((r) => r.status === "PRESENT" || r.status === "LATE").length} / ${records.length}`;

  const columns = [
    { key: "rollNumber", header: "Roll No" },
    { key: "studentName", header: "Student" },
    {
      key: "status",
      header: "Status",
      render: (r) =>
        r.status ? (
          <span
            className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
              r.status === "PRESENT"
                ? "bg-emerald-100 text-emerald-800"
                : r.status === "LATE"
                  ? "bg-amber-100 text-amber-800"
                  : r.status === "EXCUSED"
                    ? "bg-blue-100 text-blue-800"
                    : "bg-rose-100 text-rose-800"
            }`}
          >
            {r.status}
          </span>
        ) : (
          <span className="text-xs text-slate-400">Pending</span>
        )
    },
    { key: "method", header: "Method", render: (r) => r.method || "—" },
    { key: "markedAt", header: "Marked At", render: (r) => formatDateTime(r.markedAt) },
    { key: "remarks", header: "Remarks", render: (r) => r.remarks || "—" },
    {
      key: "actions",
      header: "Override",
      render: (r) => (
        <button
          type="button"
          onClick={() => {
            setOverrideTarget(r);
            setOverrideStatus(r.status || "PRESENT");
            setOverrideReason("");
          }}
          className="inline-flex items-center gap-1 rounded-md border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
        >
          <Edit3 className="h-3.5 w-3.5" />
          Override
        </button>
      )
    }
  ];

  const qrPayloadJson = qrQuery.data
    ? JSON.stringify({ sessionId, token: qrQuery.data.token })
    : "";

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <Link to="/faculty" className="inline-flex items-center gap-1 text-sm font-medium text-blue-600 hover:underline">
            <ArrowLeft className="h-4 w-4" />
            Back
          </Link>
          <div>
            <h1 className="text-2xl font-bold text-slate-900">
              {session ? `${session.subjectCode} — ${session.subjectName}` : `Session #${sessionId}`}
            </h1>
            {session && (
              <p className="text-xs text-slate-500">
                {session.departmentCode}-{session.sectionName} · {formatTime(session.startTime)}–{formatTime(session.endTime)} · Present: {presentTotal}
              </p>
            )}
          </div>
        </div>

        <div className="flex items-center gap-3">
          {isOpen && (
            <span
              className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ${
                wsConnected ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-800"
              }`}
            >
              <Radio className="h-3.5 w-3.5" />
              {wsConnected ? "Live WebSocket Connected" : "Connecting Live Feed..."}
            </span>
          )}
          {isOpen && (
            <button
              type="button"
              onClick={() => closeMut.mutate()}
              disabled={closeMut.isPending}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800"
            >
              <Square className="h-3.5 w-3.5" />
              Close Session
            </button>
          )}
        </div>
      </div>

      {isOpen && qrQuery.data && (
        <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm flex flex-col md:flex-row items-center justify-around gap-8">
          <div className="p-4 rounded-2xl border-2 border-slate-900 bg-white">
            <QRCodeSVG value={qrPayloadJson} size={240} level="M" />
          </div>
          <div className="text-center md:text-left space-y-3">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              6-Digit Rotating Code
            </p>
            <p className="text-5xl font-black tracking-widest font-mono text-slate-900">
              {qrQuery.data.code6Digit}
            </p>
            <div className="space-y-1">
              <p className="text-sm text-slate-600">
                Rotates in <strong className="text-blue-600">{countdown}s</strong> (every {qrQuery.data.rotationSeconds}s)
              </p>
              <div className="h-2 w-64 rounded-full bg-slate-200 overflow-hidden mx-auto md:mx-0">
                <div
                  className="h-full bg-blue-600 transition-all duration-500"
                  style={{
                    width: `${Math.min(100, Math.round((countdown / qrQuery.data.rotationSeconds) * 100))}%`
                  }}
                />
              </div>
            </div>
          </div>
        </section>
      )}

      <DataTable
        columns={columns}
        rows={records}
        rowKey={(r) => r.studentId}
        loading={recordsQuery.isLoading}
        emptyTitle="No enrolled students"
        emptyDescription="Active enrollments in this offering will appear here."
      />

      {overrideTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4" role="dialog" aria-modal="true">
          <div className="w-full max-w-md rounded-xl bg-white p-6 shadow-xl space-y-4">
            <h2 className="text-lg font-semibold text-slate-900">
              Manual Override — {overrideTarget.rollNumber} ({overrideTarget.studentName})
            </h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                overrideMut.mutate({
                  studentId: overrideTarget.studentId,
                  payload: { status: overrideStatus, reason: overrideReason }
                });
              }}
              className="space-y-4"
            >
              <div>
                <label htmlFor="ovr-status" className="block text-sm font-medium text-slate-700">
                  New Status
                </label>
                <select
                  id="ovr-status"
                  value={overrideStatus}
                  onChange={(e) => setOverrideStatus(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
                >
                  <option value="PRESENT">PRESENT</option>
                  <option value="LATE">LATE</option>
                  <option value="ABSENT">ABSENT</option>
                  <option value="EXCUSED">EXCUSED</option>
                </select>
              </div>
              <div>
                <label htmlFor="ovr-reason" className="block text-sm font-medium text-slate-700">
                  Mandatory Reason (min 10 characters)
                </label>
                <textarea
                  id="ovr-reason"
                  required
                  minLength={10}
                  rows={3}
                  value={overrideReason}
                  onChange={(e) => setOverrideReason(e.target.value)}
                  placeholder="Explain why this attendance record is being overridden..."
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setOverrideTarget(null)}
                  className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={overrideMut.isPending || overrideReason.trim().length < 10}
                  className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
                >
                  {overrideMut.isPending ? "Saving..." : "Save Override"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
