import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { adminApi } from "../../api/endpoints";
import { ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { extractApiError } from "../../utils/format";

export function AdminSettingsPage() {
  const toast = useToast();
  const queryClient = useQueryClient();

  const settingsQuery = useQuery({ queryKey: ["admin", "settings"], queryFn: adminApi.getSettings });
  const [form, setForm] = useState({
    minAttendancePercent: 75,
    absentStreakThreshold: 3,
    geofenceEnforced: false,
    qrRotationSeconds: 20,
    lateAfterMinutes: 10
  });

  useEffect(() => {
    if (settingsQuery.data) {
      setForm(settingsQuery.data);
    }
  }, [settingsQuery.data]);

  const saveMut = useMutation({
    mutationFn: (payload) => adminApi.updateSettings(payload),
    onSuccess: () => {
      toast.success("System settings saved");
      queryClient.invalidateQueries({ queryKey: ["admin", "settings"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (settingsQuery.isError) {
    return <ErrorBanner message={extractApiError(settingsQuery.error)} onRetry={() => settingsQuery.refetch()} />;
  }

  return (
    <div className="max-w-xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">System Settings</h1>
        <p className="text-sm text-slate-500">Global attendance thresholds, QR rotation, and geofence enforcement.</p>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          saveMut.mutate({
            minAttendancePercent: Number(form.minAttendancePercent),
            absentStreakThreshold: Number(form.absentStreakThreshold),
            geofenceEnforced: Boolean(form.geofenceEnforced),
            qrRotationSeconds: Number(form.qrRotationSeconds),
            lateAfterMinutes: Number(form.lateAfterMinutes)
          });
        }}
        className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm space-y-4"
      >
        <div>
          <label htmlFor="min-att" className="block text-sm font-medium text-slate-700">
            Minimum Attendance Percentage (%)
          </label>
          <input
            id="min-att"
            type="number"
            min={1}
            max={100}
            value={form.minAttendancePercent}
            onChange={(e) => setForm({ ...form, minAttendancePercent: e.target.value })}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div>
          <label htmlFor="streak" className="block text-sm font-medium text-slate-700">
            Absent Streak Alert Threshold
          </label>
          <input
            id="streak"
            type="number"
            min={1}
            max={30}
            value={form.absentStreakThreshold}
            onChange={(e) => setForm({ ...form, absentStreakThreshold: e.target.value })}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div>
          <label htmlFor="qr-rot" className="block text-sm font-medium text-slate-700">
            QR Rotation Interval (seconds)
          </label>
          <input
            id="qr-rot"
            type="number"
            min={5}
            max={120}
            value={form.qrRotationSeconds}
            onChange={(e) => setForm({ ...form, qrRotationSeconds: e.target.value })}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div>
          <label htmlFor="late-min" className="block text-sm font-medium text-slate-700">
            Mark LATE After (minutes)
          </label>
          <input
            id="late-min"
            type="number"
            min={0}
            max={120}
            value={form.lateAfterMinutes}
            onChange={(e) => setForm({ ...form, lateAfterMinutes: e.target.value })}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <label className="flex items-center gap-2.5 pt-1 text-sm font-medium text-slate-800">
          <input
            type="checkbox"
            checked={Boolean(form.geofenceEnforced)}
            onChange={(e) => setForm({ ...form, geofenceEnforced: e.target.checked })}
          />
          Enforce Classroom Geofence on Attendance Mark
        </label>

        <button
          type="submit"
          disabled={saveMut.isPending}
          className="rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
        >
          {saveMut.isPending ? "Saving..." : "Save Settings"}
        </button>
      </form>
    </div>
  );
}
