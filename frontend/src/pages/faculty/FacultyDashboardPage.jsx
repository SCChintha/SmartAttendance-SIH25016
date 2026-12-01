import { Link } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Play, QrCode, Square, XCircle } from "lucide-react";
import { facultyApi } from "../../api/endpoints";
import { CardSkeleton } from "../../components/Skeleton";
import { EmptyState, ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { extractApiError, formatTime } from "../../utils/format";

export function FacultyDashboardPage() {
  const toast = useToast();
  const queryClient = useQueryClient();

  const todayQuery = useQuery({ queryKey: ["faculty", "today"], queryFn: facultyApi.today });
  const mappingsQuery = useQuery({ queryKey: ["faculty", "mappings"], queryFn: facultyApi.mappings });

  const openMut = useMutation({
    mutationFn: (id) => facultyApi.openSession(id),
    onSuccess: () => {
      toast.success("Session opened");
      queryClient.invalidateQueries({ queryKey: ["faculty", "today"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const closeMut = useMutation({
    mutationFn: (id) => facultyApi.closeSession(id),
    onSuccess: () => {
      toast.success("Session closed and absentees recorded");
      queryClient.invalidateQueries({ queryKey: ["faculty", "today"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const cancelMut = useMutation({
    mutationFn: (id) => facultyApi.cancelSession(id),
    onSuccess: () => {
      toast.info("Session cancelled");
      queryClient.invalidateQueries({ queryKey: ["faculty", "today"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (todayQuery.isLoading) {
    return (
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <CardSkeleton />
        <CardSkeleton />
      </div>
    );
  }

  if (todayQuery.isError) {
    return <ErrorBanner message={extractApiError(todayQuery.error)} onRetry={() => todayQuery.refetch()} />;
  }

  const sessions = todayQuery.data || [];
  const approvedCount = (mappingsQuery.data || []).filter((m) => m.status === "APPROVED").length;
  const pendingCount = (mappingsQuery.data || []).filter((m) => m.status === "PENDING").length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Faculty Dashboard — Today's Sessions</h1>
          <p className="text-sm text-slate-500">
            Approved offerings: {approvedCount} · Pending approval: {pendingCount}
          </p>
        </div>
        <Link
          to="/faculty/mappings"
          className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          Manage Course Mappings
        </Link>
      </div>

      {sessions.length === 0 ? (
        <EmptyState
          title="No sessions scheduled today"
          description="Timetable slots assigned to you for today will appear here automatically."
        />
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {sessions.map((s) => (
            <div key={s.id} className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm space-y-4">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <h2 className="text-base font-semibold text-slate-900">
                    {s.subjectCode} — {s.subjectName}
                  </h2>
                  <p className="text-xs text-slate-500 mt-0.5">
                    {s.departmentCode}-{s.sectionName} · {formatTime(s.startTime)}–{formatTime(s.endTime)} · {s.roomName}
                  </p>
                </div>
                <span
                  className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                    s.status === "OPEN"
                      ? "bg-emerald-100 text-emerald-800"
                      : s.status === "CLOSED"
                        ? "bg-slate-100 text-slate-700"
                        : s.status === "CANCELLED"
                          ? "bg-rose-100 text-rose-800"
                          : "bg-amber-100 text-amber-800"
                  }`}
                >
                  {s.status}
                </span>
              </div>

              <div className="flex items-center justify-between text-xs text-slate-600 border-t border-slate-100 pt-3">
                <span>
                  Marked: <strong>{s.presentCount}</strong> / {s.totalEnrolled}
                </span>
                <div className="flex flex-wrap items-center gap-2">
                  {s.status === "SCHEDULED" && (
                    <button
                      type="button"
                      onClick={() => openMut.mutate(s.id)}
                      disabled={openMut.isPending}
                      className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-3 py-1.5 font-semibold text-white hover:bg-emerald-700"
                    >
                      <Play className="h-3.5 w-3.5" />
                      Open
                    </button>
                  )}
                  {(s.status === "OPEN" || s.status === "CLOSED") && (
                    <Link
                      to={`/faculty/sessions/${s.id}`}
                      className="inline-flex items-center gap-1 rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white hover:bg-blue-700"
                    >
                      <QrCode className="h-3.5 w-3.5" />
                      {s.status === "OPEN" ? "Project QR & Live List" : "View & Override"}
                    </Link>
                  )}
                  {s.status === "OPEN" && (
                    <button
                      type="button"
                      onClick={() => closeMut.mutate(s.id)}
                      disabled={closeMut.isPending}
                      className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white hover:bg-slate-800"
                    >
                      <Square className="h-3.5 w-3.5" />
                      Close
                    </button>
                  )}
                  {(s.status === "SCHEDULED" || s.status === "OPEN") && (
                    <button
                      type="button"
                      onClick={() => cancelMut.mutate(s.id)}
                      disabled={cancelMut.isPending}
                      className="inline-flex items-center gap-1 rounded-lg border border-rose-300 px-2.5 py-1.5 font-semibold text-rose-700 hover:bg-rose-50"
                    >
                      <XCircle className="h-3.5 w-3.5" />
                      Cancel
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
