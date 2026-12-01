export function StatCard({ label, value, subtitle, tone = "default", icon: Icon }) {
  const toneRing =
    tone === "danger"
      ? "border-rose-200 bg-rose-50/40"
      : tone === "success"
        ? "border-emerald-200 bg-emerald-50/40"
        : tone === "warning"
          ? "border-amber-200 bg-amber-50/40"
          : "border-slate-200 bg-white";

  return (
    <div className={`rounded-xl border p-5 shadow-sm ${toneRing}`}>
      <div className="flex items-center justify-between">
        <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
        {Icon && <Icon className="h-4 w-4 text-slate-400" aria-hidden="true" />}
      </div>
      <p className="mt-2 text-2xl font-bold text-slate-900">{value}</p>
      {subtitle && <p className="mt-1 text-xs text-slate-500">{subtitle}</p>}
    </div>
  );
}
