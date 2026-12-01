import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from "recharts";
import { Download } from "lucide-react";
import { exportApi, facultyApi } from "../../api/endpoints";
import { ChartCard } from "../../components/ChartCard";
import { StatCard } from "../../components/StatCard";
import { DataTable } from "../../components/DataTable";
import { EmptyState, ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { downloadBlob, extractApiError, formatPercent } from "../../utils/format";

export function FacultyAnalyticsPage() {
  const toast = useToast();
  const overviewQuery = useQuery({ queryKey: ["faculty", "overview"], queryFn: facultyApi.overview });
  const offerings = overviewQuery.data?.offeringAverages || [];
  const [selectedId, setSelectedId] = useState("");

  useEffect(() => {
    if (!selectedId && offerings.length > 0) {
      setSelectedId(String(offerings[0].offeringId));
    }
  }, [offerings, selectedId]);

  const analyticsQuery = useQuery({
    queryKey: ["faculty", "analytics", selectedId],
    queryFn: () => facultyApi.offeringAnalytics(selectedId),
    enabled: Boolean(selectedId)
  });

  if (overviewQuery.isError) {
    return <ErrorBanner message={extractApiError(overviewQuery.error)} onRetry={() => overviewQuery.refetch()} />;
  }

  const handleExport = async (format) => {
    if (!selectedId) return;
    try {
      const blob = await exportApi.attendance(selectedId, format);
      downloadBlob(blob, `offering-${selectedId}-attendance.${format}`);
    } catch (err) {
      toast.error(extractApiError(err, "Export failed"));
    }
  };

  const data = analyticsQuery.data;

  const studentCols = [
    { key: "rollNumber", header: "Roll No" },
    { key: "studentName", header: "Student" },
    { key: "attended", header: "Attended" },
    { key: "conducted", header: "Conducted" },
    { key: "absentCount", header: "Absences" },
    { key: "percentage", header: "Attendance %", render: (r) => formatPercent(r.percentage) }
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Class Analytics & Exports</h1>
          <p className="text-sm text-slate-500">Review per-session trends and students needing attention.</p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            aria-label="Select approved offering"
            value={selectedId}
            onChange={(e) => setSelectedId(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            {offerings.map((o) => (
              <option key={o.offeringId} value={o.offeringId}>
                {o.subjectCode} ({o.sectionName}) — {formatPercent(o.averageAttendance)}
              </option>
            ))}
          </select>
          <button
            type="button"
            disabled={!selectedId}
            onClick={() => handleExport("csv")}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Download className="h-4 w-4" />
            CSV
          </button>
          <button
            type="button"
            disabled={!selectedId}
            onClick={() => handleExport("xlsx")}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3 py-2 text-xs font-semibold text-white hover:bg-slate-800"
          >
            <Download className="h-4 w-4" />
            XLSX
          </button>
        </div>
      </div>

      {offerings.length === 0 ? (
        <EmptyState
          title="No approved offerings yet"
          description="Request course mappings and wait for administrator approval."
        />
      ) : (
        data && (
          <>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <StatCard label="Offering Average" value={formatPercent(data.averageAttendance)} />
              <StatCard label="Closed Sessions" value={data.closedSessionCount} />
              <StatCard
                label="Students Below Threshold"
                value={data.belowThresholdStudents.length}
                tone={data.belowThresholdStudents.length > 0 ? "danger" : "success"}
              />
            </div>

            <ChartCard title="Per-Session Attendance Trend" subtitle={`${data.subjectCode} (${data.sectionName})`}>
              {data.sessionTrend.length === 0 ? (
                <EmptyState title="No closed sessions yet" />
              ) : (
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={data.sessionTrend}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                      <XAxis dataKey="sessionDate" fontSize={12} />
                      <YAxis domain={[0, 100]} fontSize={12} />
                      <Tooltip />
                      <Line type="monotone" dataKey="percentage" name="Attendance %" stroke="#2563eb" strokeWidth={2} />
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              )}
            </ChartCard>

            <div className="space-y-3">
              <h2 className="text-base font-semibold text-slate-900">Students Below Threshold</h2>
              <DataTable
                columns={studentCols}
                rows={data.belowThresholdStudents}
                rowKey={(r) => r.studentId}
                emptyTitle="No shortage students"
                emptyDescription="All students in this offering meet the attendance threshold."
              />
            </div>

            <div className="space-y-3">
              <h2 className="text-base font-semibold text-slate-900">Most Absent Students</h2>
              <DataTable
                columns={studentCols}
                rows={data.mostAbsentStudents}
                rowKey={(r) => r.studentId}
              />
            </div>
          </>
        )
      )}
    </div>
  );
}
