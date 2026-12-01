import { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { CheckCircle2, ShieldAlert, ShieldCheck } from "lucide-react";
import { adminApi } from "../../api/endpoints";
import { DataTable } from "../../components/DataTable";
import { ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { extractApiError, formatDateTime } from "../../utils/format";

export function AdminAuditLogPage() {
  const toast = useToast();
  const [page, setPage] = useState(0);
  const [action, setAction] = useState("");
  const [verifyResult, setVerifyResult] = useState(null);

  const auditQuery = useQuery({
    queryKey: ["admin", "audit", page, action],
    queryFn: () => adminApi.listAudit({ page, size: 20, ...(action ? { action } : {}) })
  });

  const verifyMut = useMutation({
    mutationFn: adminApi.verifyAudit,
    onSuccess: (res) => {
      setVerifyResult(res);
      if (res.valid) toast.success(res.message);
      else toast.error(res.message);
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (auditQuery.isError) {
    return <ErrorBanner message={extractApiError(auditQuery.error)} onRetry={() => auditQuery.refetch()} />;
  }

  const data = auditQuery.data;

  const columns = [
    { key: "sequenceNo", header: "Seq #" },
    { key: "action", header: "Action" },
    { key: "actorEmail", header: "Actor", render: (r) => r.actorEmail || r.actorRole || "SYSTEM" },
    { key: "entityType", header: "Entity", render: (r) => `${r.entityType}:${r.entityId}` },
    { key: "ipAddress", header: "IP", render: (r) => r.ipAddress || "—" },
    { key: "occurredAt", header: "Occurred At", render: (r) => formatDateTime(r.occurredAt) },
    {
      key: "recordHash",
      header: "Record Hash",
      render: (r) => <span className="font-mono text-xs">{r.recordHash.slice(0, 14)}…</span>
    }
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Tamper-Evident Audit Log</h1>
          <p className="text-sm text-slate-500">Append-only SHA-256 hash chain protected by database triggers.</p>
        </div>

        <div className="flex items-center gap-2">
          <input
            type="search"
            aria-label="Filter by exact action"
            value={action}
            onChange={(e) => {
              setAction(e.target.value);
              setPage(0);
            }}
            placeholder="Filter action (e.g. LOGIN_SUCCESS)"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          />
          <button
            type="button"
            onClick={() => verifyMut.mutate()}
            disabled={verifyMut.isPending}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800"
          >
            <ShieldCheck className="h-4 w-4" />
            {verifyMut.isPending ? "Verifying..." : "Verify Hash Chain"}
          </button>
        </div>
      </div>

      {verifyResult && (
        <div
          role="status"
          className={`flex items-center gap-3 rounded-xl border p-4 text-sm font-medium ${
            verifyResult.valid
              ? "border-emerald-200 bg-emerald-50 text-emerald-900"
              : "border-rose-200 bg-rose-50 text-rose-900"
          }`}
        >
          {verifyResult.valid ? (
            <CheckCircle2 className="h-5 w-5 text-emerald-600 shrink-0" />
          ) : (
            <ShieldAlert className="h-5 w-5 text-rose-600 shrink-0" />
          )}
          <div>
            <p>{verifyResult.message}</p>
            {verifyResult.firstBrokenSequenceNo && (
              <p className="text-xs">First broken sequence_no: {verifyResult.firstBrokenSequenceNo}</p>
            )}
          </div>
        </div>
      )}

      <DataTable
        columns={columns}
        rows={data?.content || []}
        loading={auditQuery.isLoading}
        page={data?.number || 0}
        totalPages={data?.totalPages || 1}
        totalElements={data?.totalElements}
        onPageChange={setPage}
      />
    </div>
  );
}
