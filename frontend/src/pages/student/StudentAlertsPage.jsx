import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertTriangle, Check } from "lucide-react";
import { studentApi } from "../../api/endpoints";
import { EmptyState, ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { extractApiError, formatDateTime, formatPercent } from "../../utils/format";

export function StudentAlertsPage() {
  const toast = useToast();
  const queryClient = useQueryClient();

  const alertsQuery = useQuery({ queryKey: ["student", "alerts"], queryFn: studentApi.alerts });

  const ackMutation = useMutation({
    mutationFn: (id) => studentApi.acknowledgeAlert(id),
    onSuccess: () => {
      toast.success("Alert acknowledged");
      queryClient.invalidateQueries({ queryKey: ["student", "alerts"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (alertsQuery.isError) {
    return <ErrorBanner message={extractApiError(alertsQuery.error)} onRetry={() => alertsQuery.refetch()} />;
  }

  const alerts = alertsQuery.data || [];

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Attendance Alerts</h1>
        <p className="text-sm text-slate-500">Shortage and consecutive absence notifications.</p>
      </div>

      {alerts.length === 0 ? (
        <EmptyState title="No active alerts" description="You are currently meeting attendance requirements." />
      ) : (
        <div className="space-y-3">
          {alerts.map((a) => (
            <div
              key={a.id}
              className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-amber-200 bg-amber-50/60 p-4"
            >
              <div className="flex items-start gap-3">
                <AlertTriangle className="h-5 w-5 text-amber-600 mt-0.5 shrink-0" />
                <div>
                  <p className="font-semibold text-slate-900">
                    {a.subjectCode} — {a.subjectName}
                  </p>
                  <p className="text-sm text-slate-700">
                    {a.type === "LOW_ATTENDANCE"
                      ? `Attendance dropped to ${formatPercent(a.percentage)}`
                      : `Consecutive absent streak: ${a.streakCount} classes (${formatPercent(a.percentage)})`}
                  </p>
                  <p className="text-xs text-slate-500 mt-1">Triggered {formatDateTime(a.createdAt)}</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => ackMutation.mutate(a.id)}
                disabled={ackMutation.isPending}
                className="inline-flex items-center gap-1.5 rounded-lg bg-white border border-amber-300 px-3 py-1.5 text-xs font-semibold text-amber-900 hover:bg-amber-100"
              >
                <Check className="h-4 w-4" />
                Acknowledge
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
