import { Link, useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { ArrowLeft } from "lucide-react";
import { studentApi } from "../../api/endpoints";
import { DataTable } from "../../components/DataTable";
import { ErrorBanner } from "../../components/StateBlocks";
import { extractApiError, formatDateTime } from "../../utils/format";

export function SubjectDetailPage() {
  const { offeringId } = useParams();

  const historyQuery = useQuery({
    queryKey: ["student", "history", offeringId],
    queryFn: () => studentApi.history(offeringId)
  });

  if (historyQuery.isError) {
    return <ErrorBanner message={extractApiError(historyQuery.error)} onRetry={() => historyQuery.refetch()} />;
  }

  const columns = [
    { key: "sessionDate", header: "Date" },
    { key: "roomName", header: "Room" },
    {
      key: "status",
      header: "Status",
      render: (r) => (
        <span
          className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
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
      )
    },
    { key: "method", header: "Method" },
    { key: "markedAt", header: "Marked At", render: (r) => formatDateTime(r.markedAt) },
    { key: "remarks", header: "Remarks", render: (r) => r.remarks || "—" }
  ];

  return (
    <div className="space-y-5">
      <div className="flex items-center gap-3">
        <Link to="/student" className="inline-flex items-center gap-1 text-sm font-medium text-blue-600 hover:underline">
          <ArrowLeft className="h-4 w-4" />
          Back
        </Link>
        <h1 className="text-2xl font-bold text-slate-900">Subject Attendance History</h1>
      </div>

      <DataTable
        columns={columns}
        rows={historyQuery.data || []}
        rowKey={(r) => r.recordId}
        loading={historyQuery.isLoading}
        emptyTitle="No attendance records yet"
        emptyDescription="Attendance records for this offering will appear after sessions run."
      />
    </div>
  );
}
