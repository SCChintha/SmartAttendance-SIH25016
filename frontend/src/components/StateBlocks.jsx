import { AlertTriangle, Inbox } from "lucide-react";

export function EmptyState({ title = "No data yet", description = "Records will appear here once available.", action }) {
  return (
    <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-slate-300 bg-white py-12 px-6 text-center">
      <Inbox className="h-10 w-10 text-slate-400 mb-3" aria-hidden="true" />
      <h3 className="text-sm font-semibold text-slate-900">{title}</h3>
      <p className="mt-1 text-sm text-slate-500 max-w-md">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function ErrorBanner({ message, onRetry }) {
  return (
    <div
      role="alert"
      className="flex items-center justify-between gap-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-rose-900"
    >
      <div className="flex items-center gap-2.5 text-sm font-medium">
        <AlertTriangle className="h-5 w-5 text-rose-600 shrink-0" aria-hidden="true" />
        <span>{message || "Failed to load data."}</span>
      </div>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="rounded-md bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-rose-700"
        >
          Retry
        </button>
      )}
    </div>
  );
}
