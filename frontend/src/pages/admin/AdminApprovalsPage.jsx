import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, X } from "lucide-react";
import { adminApi } from "../../api/endpoints";
import { DataTable } from "../../components/DataTable";
import { ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { extractApiError, formatDateTime } from "../../utils/format";

export function AdminApprovalsPage() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState("PENDING");

  const mappingsQuery = useQuery({
    queryKey: ["admin", "mappings", status, page],
    queryFn: () => adminApi.listMappings({ ...(status ? { status } : {}), page, size: 15 })
  });

  const decideMut = useMutation({
    mutationFn: ({ id, decision }) => adminApi.decideMapping(id, decision),
    onSuccess: (res) => {
      toast.success(`Mapping ${res.status.toLowerCase()}`);
      queryClient.invalidateQueries({ queryKey: ["admin", "mappings"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (mappingsQuery.isError) {
    return <ErrorBanner message={extractApiError(mappingsQuery.error)} onRetry={() => mappingsQuery.refetch()} />;
  }

  const data = mappingsQuery.data;

  const columns = [
    { key: "employeeId", header: "Emp ID" },
    { key: "facultyName", header: "Faculty" },
    { key: "subject", header: "Subject", render: (m) => `${m.offering.subjectCode} — ${m.offering.subjectName}` },
    { key: "section", header: "Section", render: (m) => `${m.offering.departmentCode}-${m.offering.sectionName}` },
    { key: "status", header: "Status" },
    { key: "reviewedAt", header: "Reviewed", render: (m) => formatDateTime(m.reviewedAt) },
    {
      key: "actions",
      header: "Decision",
      render: (m) =>
        m.status === "PENDING" ? (
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => decideMut.mutate({ id: m.id, decision: "APPROVED" })}
              className="inline-flex items-center gap-1 rounded-md bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
            >
              <Check className="h-3.5 w-3.5" />
              Approve
            </button>
            <button
              type="button"
              onClick={() => decideMut.mutate({ id: m.id, decision: "REJECTED" })}
              className="inline-flex items-center gap-1 rounded-md border border-rose-300 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
            >
              <X className="h-3.5 w-3.5" />
              Reject
            </button>
          </div>
        ) : (
          <span className="text-xs text-slate-400">Decided</span>
        )
    }
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Faculty Mapping Approvals</h1>
          <p className="text-sm text-slate-500">Approve or reject faculty requests to teach course offerings.</p>
        </div>
        <select
          aria-label="Filter mappings by status"
          value={status}
          onChange={(e) => {
            setStatus(e.target.value);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="PENDING">PENDING</option>
          <option value="APPROVED">APPROVED</option>
          <option value="REJECTED">REJECTED</option>
          <option value="">All</option>
        </select>
      </div>

      <DataTable
        columns={columns}
        rows={data?.content || []}
        loading={mappingsQuery.isLoading}
        page={data?.number || 0}
        totalPages={data?.totalPages || 1}
        totalElements={data?.totalElements}
        onPageChange={setPage}
      />
    </div>
  );
}
