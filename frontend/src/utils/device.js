const DEVICE_KEY = "smartattend_device_id";

export function getOrCreateDeviceId() {
  let existing = localStorage.getItem(DEVICE_KEY);
  if (!existing) {
    existing =
      typeof crypto !== "undefined" && crypto.randomUUID
        ? crypto.randomUUID()
        : `${Date.now()}-${Math.random().toString(36).slice(2, 12)}`;
    localStorage.setItem(DEVICE_KEY, existing);
  }
  return existing;
}
