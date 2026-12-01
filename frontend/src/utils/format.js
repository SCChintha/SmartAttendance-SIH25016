export function formatPercent(value) {
  if (value === null || value === undefined) return "N/A";
  return `${Number(value).toFixed(2)}%`;
}

export function formatDateTime(value) {
  if (!value) return "—";
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return String(value);
  return d.toLocaleString();
}

export function formatTime(timeStr) {
  if (!timeStr) return "—";
  return String(timeStr).slice(0, 5);
}

export const DAY_NAMES = ["", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

export function extractApiError(err, fallback = "Something went wrong") {
  const data = err?.response?.data;
  if (data?.message) {
    if (Array.isArray(data.fieldErrors) && data.fieldErrors.length > 0) {
      const details = data.fieldErrors.map((f) => `${f.field}: ${f.message}`).join("; ");
      return `${data.message} (${details})`;
    }
    return data.message;
  }
  return err?.message || fallback;
}

export function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}
