import { useQuery } from "@tanstack/react-query";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from "recharts";
import { AlertOctagon, Building2, CheckCircle2, GraduationCap, Users } from "lucide-react";
import { adminApi } from "../../api/endpoints";
import { StatCard } from "../../components/StatCard";
import { ChartCard } from "../../components/ChartCard";
import { DataTable } from "../../components/DataTable";
import { CardSkeleton } from "../../components/Skeleton";
import { EmptyState, ErrorBanner } from "../../components/StateBlocks";
import { extractApiError, formatPercent } from "../../utils/format";

export function AdminDashboardPage() {
  const overviewQuery = useQuery({
    queryKey: ["admin", "overview"],
    queryFn: adminApi.analyticsOverview
  });

  if (overviewQuery.isLoading) {
    return (
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <CardSkeleton />
        <CardSkeleton />
        <CardSkeleton />
        <CardSkeleton />
      </div>
    );
  }

  if (overviewQuery.isError) {
    return <ErrorBanner message={extractApiError(overviewQuery.error)} onRetry={() => overviewQuery.refetch()} />;
  }

  const d = overviewQuery.data;
  const sectionChartData = (d.sectionComparisons || []).map((s) => ({
    label: `${s.departmentCode}-${s.sectionName}`,
    percentage: s.percentage ?? 0,
    shortage: s.shortageStudentCount
  }));

  const flagCols = [
    { key: "sequenceNo", header: "Seq #" },
    {
      key: "action",
      header: "Flag Type",
      render: (r) => (
        <span className="rounded-full bg-rose-100 px-2 py-0.5 text-xs font-semibold text-rose-800">{r.action}</span>
      )
    },
    { key: "actorEmail", header: "Actor", render: (r) => r.actorEmail || `User #${r.actorUserId}` },
    { key: "ipAddress", header: "IP", render: (r) => r.ipAddress || "—" },
    { key: "occurredAt", header: "Occurred At" }
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Institution Overview</h1>
        <p className="text-sm text-slate-500">Campus-wide attendance metrics, section comparisons, and security flags.</p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Overall Attendance"
          value={formatPercent(d.overallAttendancePercent)}
          subtitle={`${d.totalSessionsClosed} closed sessions`}
          icon={CheckCircle2}
        />
        <StatCard label="Total Students" value={d.totalStudents} icon={GraduationCap} />
        <StatCard label="Total Faculty" value={d.totalFaculty} icon={Users} />
        <StatCard
          label="Shortage Cases"
          value={d.totalShortageCount}
          subtitle="Enrollments below threshold"
          tone={d.totalShortageCount > 0 ? "warning" : "success"}
          icon={Building2}
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <ChartCard title="Department / Section Comparison" subtitle="Average attendance % and shortage count">
          {sectionChartData.length === 0 ? (
            <EmptyState title="No section data yet" />
          ) : (
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={sectionChartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="label" fontSize={12} />
                  <YAxis domain={[0, 100]} fontSize={12} />
                  <Tooltip />
                  <Bar dataKey="percentage" name="Attendance %" fill="#2563eb" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </ChartCard>

        <ChartCard title="Daily Attendance Trend" subtitle="Last 30 closed session dates">
          {(d.dailyTrend || []).length === 0 ? (
            <EmptyState title="No closed session history yet" />
          ) : (
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={d.dailyTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="date" fontSize={11} />
                  <YAxis domain={[0, 100]} fontSize={12} />
                  <Tooltip />
                  <Line type="monotone" dataKey="percentage" name="Attendance %" stroke="#059669" strokeWidth={2} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          )}
        </ChartCard>
      </div>

      <ChartCard title="Day-of-Week Attendance Heatmap" subtitle="Attendance intensity Monday through Sunday">
        {(d.dayHeatmap || []).length === 0 ? (
          <EmptyState title="No day-of-week data yet" />
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-3">
            {d.dayHeatmap.map((cell) => {
              const pct = cell.percentage ?? 0;
              const bg =
                pct >= 85
                  ? "bg-emerald-100 border-emerald-300 text-emerald-950"
                  : pct >= 75
                    ? "bg-blue-100 border-blue-300 text-blue-950"
                    : "bg-rose-100 border-rose-300 text-rose-950";
              return (
                <div key={cell.dayOfWeek} className={`rounded-xl border p-3 text-center ${bg}`}>
                  <p className="text-xs font-semibold uppercase">{cell.dayName.slice(0, 3)}</p>
                  <p className="mt-1 text-lg font-bold">{formatPercent(cell.percentage)}</p>
                  <p className="text-[11px] opacity-80">
                    {cell.attended}/{cell.conducted}
                  </p>
                </div>
              );
            })}
          </div>
        )}
      </ChartCard>

      <div className="space-y-3">
        <div className="flex items-center gap-2">
          <AlertOctagon className="h-5 w-5 text-rose-600" />
          <h2 className="text-base font-semibold text-slate-900">Flagged Device & Geofence Attempts</h2>
        </div>
        <DataTable
          columns={flagCols}
          rows={d.flaggedProxyAttempts || []}
          rowKey={(r) => r.sequenceNo}
          emptyTitle="No suspicious attempts"
          emptyDescription="Device mismatch, suspected proxy, and geofence failures appear here."
        />
      </div>
    </div>
  );
}
