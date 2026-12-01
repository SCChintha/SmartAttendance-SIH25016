import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { catalogApi, facultyApi } from "../../api/endpoints";
import { DataTable } from "../../components/DataTable";
import { ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { extractApiError, formatDateTime } from "../../utils/format";

export function FacultyMappingsPage() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const [offeringId, setOfferingId] = useState("");

  const mappingsQuery = useQuery({ queryKey: ["faculty", "mappings"], queryFn: facultyApi.mappings });
  const offeringsQuery = useQuery({
    queryKey: ["catalog", "offerings"],
    queryFn: () => catalogApi.listOfferings({ page: 0, size: 200 })
  });

  const requestMut = useMutation({
    mutationFn: (id) => facultyApi.requestMapping(Number(id)),
    onSuccess: () => {
      toast.success("Mapping requested (pending admin approval)");
      setOfferingId("");
      queryClient.invalidateQueries({ queryKey: ["faculty", "mappings"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (mappingsQuery.isError) {
    return <ErrorBanner message={extractApiError(mappingsQuery.error)} onRetry={() => mappingsQuery.refetch()} />;
  }

  const mappings = mappingsQuery.data || [];
  const offerings = offeringsQuery.data?.content || [];

  const columns = [
    { key: "subject", header: "Subject", render: (m) => `${m.offering.subjectCode} — ${m.offering.subjectName}` },
    { key: "section", header: "Section", render: (m) => `${m.offering.departmentCode}-${m.offering.sectionName}` },
    { key: "term", header: "Term", render: (m) => m.offering.termName },
    {
      key: "status",
      header: "Status",
      render: (m) => (
        <span
          className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
            m.status === "APPROVED"
              ? "bg-emerald-100 text-emerald-800"
              : m.status === "REJECTED"
                ? "bg-rose-100 text-rose-800"
                : "bg-amber-100 text-amber-800"
          }`}
        >
          {m.status}
        </span>
      )
    },
    { key: "reviewedAt", header: "Reviewed At", render: (m) => formatDateTime(m.reviewedAt) }
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Course Offering Mappings</h1>
        <p className="text-sm text-slate-500">Only APPROVED mappings allow opening attendance sessions.</p>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (offeringId) requestMut.mutate(offeringId);
        }}
        className="flex flex-wrap items-end gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm"
      >
        <div className="flex-1 min-w-[240px]">
          <label htmlFor="req-offering" className="block text-xs font-semibold text-slate-600">
            Request Offering Mapping
          </label>
          <select
            id="req-offering"
            value={offeringId}
            onChange={(e) => setOfferingId(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
          >
            <option value="">Select course offering</option>
            {offerings.map((o) => (
              <option key={o.id} value={o.id}>
                {o.subjectCode} — {o.subjectName} ({o.departmentCode}-{o.sectionName}, {o.termName})
              </option>
            ))}
          </select>
        </div>
        <button
          type="submit"
          disabled={!offeringId || requestMut.isPending}
          className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
        >
          <Plus className="h-4 w-4" />
          Request Mapping
        </button>
      </form>

      <DataTable
        columns={columns}
        rows={mappings}
        loading={mappingsQuery.isLoading}
        emptyTitle="No mappings requested"
        emptyDescription="Select an offering above to request teaching access."
      />
    </div>
  );
}
