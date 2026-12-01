import { Link } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  BarChart,
  Bar,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from "recharts";
import { AlertTriangle, BookOpen, CalendarCheck, Download, Plus, QrCode } from "lucide-react";
import { exportApi, profileApi, studentApi } from "../../api/endpoints";
import { StatCard } from "../../components/StatCard";
import { ChartCard } from "../../components/ChartCard";
import { CardSkeleton } from "../../components/Skeleton";
import { EmptyState, ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { downloadBlob, extractApiError, formatPercent, formatTime } from "../../utils/format";

export function StudentDashboardPage() {
  const toast = useToast();
  const queryClient = useQueryClient();

  const profileQuery = useQuery({ queryKey: ["profile", "me"], queryFn: profileApi.getMe });
  const summaryQuery = useQuery({ queryKey: ["student", "summary"], queryFn: studentApi.summary });
  const todayQuery = useQuery({ queryKey: ["student", "today"], queryFn: studentApi.today });
  const analyticsQuery = useQuery({ queryKey: ["student", "analytics"], queryFn: studentApi.analytics });
  const alertsQuery = useQuery({ queryKey: ["student", "alerts"], queryFn: studentApi.alerts });
  const availableQuery = useQuery({ queryKey: ["student", "available"], queryFn: studentApi.availableOfferings });

  const enrollMutation = useMutation({
    mutationFn: (offeringId) => studentApi.enroll(offeringId),
    onSuccess: () => {
      toast.success("Enrolled in subject");
      queryClient.invalidateQueries({ queryKey: ["student"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (summaryQuery.isLoading) {
    return (
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <CardSkeleton />
        <CardSkeleton />
        <CardSkeleton />
      </div>
    );
  }

  if (summaryQuery.isError) {
    return <ErrorBanner message={extractApiError(summaryQuery.error)} onRetry={() => summaryQuery.refetch()} />;
  }

  const summary = summaryQuery.data;
  const todaySessions = todayQuery.data || [];
  const alerts = alertsQuery.data || [];
  const monthlyTrend = analyticsQuery.data?.monthlyTrend || [];
  const enrolledIds = new Set((summary?.offerings || []).map((o) => o.offeringId));
  const unEnrolled = (availableQuery.data || []).filter((o) => !enrolledIds.has(o.id));
  const studentId = profileQuery.data?.studentProfile?.id;

  const handleExport = async (format) => {
    try {
      const blob = await exportApi.student(studentId, format);
      downloadBlob(blob, `my-attendance.${format}`);
    } catch (err) {
      toast.error(extractApiError(err, "Export failed"));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Student Dashboard</h1>
          <p className="text-sm text-slate-500">
            Roll: {profileQuery.data?.studentProfile?.rollNumber || "—"} · Threshold: {summary.minAttendancePercent}%
          </p>
        </div>
        <div className="flex items-center gap-2">
          {studentId && (
            <button
              type="button"
              onClick={() => handleExport("csv")}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <Download className="h-4 w-4" />
              Export CSV
            </button>
          )}
          <Link
            to="/student/mark"
            className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
          >
            <QrCode className="h-4 w-4" />
            Mark Attendance
          </Link>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Overall Attendance"
          value={formatPercent(summary.overallPercentage)}
          subtitle={`${summary.totalAttended} / ${summary.totalConducted} conducted classes`}
          tone={
            summary.overallPercentage !== null && summary.overallPercentage < summary.minAttendancePercent
              ? "danger"
              : "success"
          }
          icon={CalendarCheck}
        />
        <StatCard
          label="Enrolled Subjects"
          value={summary.offerings.length}
          subtitle="Active offerings this term"
          icon={BookOpen}
        />
        <StatCard
          label="Today's Classes"
          value={todaySessions.length}
          subtitle={`${todaySessions.filter((s) => s.status === "OPEN").length} open right now`}
          icon={QrCode}
        />
        <StatCard
          label="Active Alerts"
          value={alerts.length}
          subtitle="Shortage or streak warnings"
          tone={alerts.length > 0 ? "warning" : "default"}
          icon={AlertTriangle}
        />
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-base font-semibold text-slate-900 mb-3">Today's Sessions</h2>
        {todaySessions.length === 0 ? (
          <EmptyState
            title="No sessions scheduled today"
            description="Your enrolled offerings do not have timetable slots today."
          />
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {todaySessions.map((s) => (
              <div
                key={s.id}
                className="flex items-center justify-between gap-4 rounded-lg border border-slate-200 p-4"
              >
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-semibold text-slate-900">
                      {s.subjectCode} — {s.subjectName}
                    </span>
                    <span
                      className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                        s.status === "OPEN"
                          ? "bg-emerald-100 text-emerald-800"
                          : s.status === "CLOSED"
                            ? "bg-slate-100 text-slate-700"
                            : "bg-amber-100 text-amber-800"
                      }`}
                    >
                      {s.status}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-slate-500">
                    {formatTime(s.startTime)} – {formatTime(s.endTime)} · {s.roomName} ({s.building}) · {s.facultyName}
                  </p>
                </div>
                {s.status === "OPEN" && (
                  <Link
                    to={`/student/mark?sessionId=${s.id}`}
                    className="shrink-0 rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
                  >
                    Mark Now
                  </Link>
                )}
              </div>
            ))}
          </div>
        )}
      </section>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <ChartCard title="Monthly Attendance Trend" subtitle="Attended vs conducted across months">
          {monthlyTrend.length === 0 ? (
            <EmptyState title="No closed sessions yet" description="Trend appears once sessions close." />
          ) : (
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={monthlyTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="month" fontSize={12} />
                  <YAxis domain={[0, 100]} fontSize={12} />
                  <Tooltip />
                  <Bar dataKey="percentage" name="Attendance %" fill="#2563eb" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </ChartCard>

        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-base font-semibold text-slate-900 mb-3">Per-Subject Attendance</h2>
          {summary.offerings.length === 0 ? (
            <EmptyState title="No active enrollments" description="Enroll in a section offering below." />
          ) : (
            <div className="space-y-3">
              {summary.offerings.map((off) => (
                <Link
                  key={off.offeringId}
                  to={`/student/subjects/${off.offeringId}`}
                  className="block rounded-lg border border-slate-200 p-3.5 hover:border-blue-300 hover:bg-blue-50/30"
                >
                  <div className="flex items-center justify-between gap-2">
                    <div>
                      <p className="font-semibold text-slate-900">
                        {off.subjectCode} — {off.subjectName}
                      </p>
                      <p className="text-xs text-slate-500">
                        {off.attendedCount}/{off.conductedCount} attended
                        {off.excusedCount > 0 ? ` · ${off.excusedCount} excused` : ""}
                      </p>
                    </div>
                    <div className="text-right">
                      <p className="text-base font-bold text-slate-900">{formatPercent(off.percentage)}</p>
                      {off.shortage ? (
                        <span className="inline-block rounded bg-rose-100 px-2 py-0.5 text-[11px] font-semibold text-rose-700">
                          Need {off.classesNeeded} more
                        </span>
                      ) : (
                        <span className="inline-block rounded bg-emerald-100 px-2 py-0.5 text-[11px] font-semibold text-emerald-700">
                          On track
                        </span>
                      )}
                    </div>
                  </div>
                </Link>
              ))}
            </div>
          )}
        </section>
      </div>

      {unEnrolled.length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-base font-semibold text-slate-900 mb-3">Available Section Offerings</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {unEnrolled.map((off) => (
              <div key={off.id} className="flex items-center justify-between rounded-lg border border-slate-200 p-3">
                <div>
                  <p className="text-sm font-semibold text-slate-900">{off.subjectCode}</p>
                  <p className="text-xs text-slate-500">{off.subjectName}</p>
                </div>
                <button
                  type="button"
                  onClick={() => enrollMutation.mutate(off.id)}
                  disabled={enrollMutation.isPending}
                  className="inline-flex items-center gap-1 rounded-md bg-slate-900 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-slate-800"
                >
                  <Plus className="h-3.5 w-3.5" />
                  Enroll
                </button>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
