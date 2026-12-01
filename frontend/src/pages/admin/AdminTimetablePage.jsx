import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Trash2 } from "lucide-react";
import { adminApi, catalogApi } from "../../api/endpoints";
import { ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { DAY_NAMES, extractApiError, formatTime } from "../../utils/format";

export function AdminTimetablePage() {
  const toast = useToast();
  const queryClient = useQueryClient();

  const slotsQuery = useQuery({ queryKey: ["admin", "slots"], queryFn: () => adminApi.listSlots() });
  const offeringsQuery = useQuery({ queryKey: ["catalog", "offerings"], queryFn: () => catalogApi.listOfferings() });
  const roomsQuery = useQuery({ queryKey: ["catalog", "rooms"], queryFn: () => catalogApi.listRooms() });
  const mappingsQuery = useQuery({
    queryKey: ["admin", "mappings", "APPROVED"],
    queryFn: () => adminApi.listMappings({ status: "APPROVED", page: 0, size: 100 })
  });

  const [form, setForm] = useState({
    offeringId: "",
    facultyId: "",
    roomId: "",
    dayOfWeek: "1",
    startTime: "09:00",
    endTime: "10:00",
    validFrom: new Date().toISOString().slice(0, 10),
    validTo: new Date(Date.now() + 90 * 86400000).toISOString().slice(0, 10)
  });

  const createMut = useMutation({
    mutationFn: (payload) => adminApi.createSlot(payload),
    onSuccess: () => {
      toast.success("Timetable slot added");
      queryClient.invalidateQueries({ queryKey: ["admin", "slots"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const deleteMut = useMutation({
    mutationFn: (id) => adminApi.deleteSlot(id),
    onSuccess: () => {
      toast.info("Timetable slot deactivated");
      queryClient.invalidateQueries({ queryKey: ["admin", "slots"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (slotsQuery.isError) {
    return <ErrorBanner message={extractApiError(slotsQuery.error)} onRetry={() => slotsQuery.refetch()} />;
  }

  const slots = (slotsQuery.data?.content || []).filter((s) => s.active);
  const offerings = offeringsQuery.data?.content || [];
  const rooms = roomsQuery.data?.content || [];

  const facultyMap = new Map();
  (mappingsQuery.data?.content || []).forEach((m) => {
    if (!facultyMap.has(m.facultyId)) {
      facultyMap.set(m.facultyId, { id: m.facultyId, name: m.facultyName, employeeId: m.employeeId });
    }
  });
  const approvedFaculty = Array.from(facultyMap.values());

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Weekly Timetable Editor</h1>
        <p className="text-sm text-slate-500">Overlaps for the same room, faculty, or section are automatically rejected.</p>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          createMut.mutate({
            offeringId: Number(form.offeringId),
            facultyId: Number(form.facultyId),
            roomId: Number(form.roomId),
            dayOfWeek: Number(form.dayOfWeek),
            startTime: form.startTime,
            endTime: form.endTime,
            validFrom: form.validFrom,
            validTo: form.validTo
          });
        }}
        className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm"
      >
        <select
          required
          aria-label="Course offering"
          value={form.offeringId}
          onChange={(e) => setForm({ ...form, offeringId: e.target.value })}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
        >
          <option value="">Course Offering</option>
          {offerings.map((o) => (
            <option key={o.id} value={o.id}>
              {o.subjectCode} ({o.departmentCode}-{o.sectionName})
            </option>
          ))}
        </select>

        <select
          required
          aria-label="Faculty"
          value={form.facultyId}
          onChange={(e) => setForm({ ...form, facultyId: e.target.value })}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
        >
          <option value="">Approved Faculty</option>
          {approvedFaculty.map((f) => (
            <option key={f.id} value={f.id}>
              {f.name} ({f.employeeId})
            </option>
          ))}
        </select>

        <select
          required
          aria-label="Room"
          value={form.roomId}
          onChange={(e) => setForm({ ...form, roomId: e.target.value })}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
        >
          <option value="">Room</option>
          {rooms.map((r) => (
            <option key={r.id} value={r.id}>
              {r.name} ({r.building})
            </option>
          ))}
        </select>

        <select
          required
          aria-label="Day of week"
          value={form.dayOfWeek}
          onChange={(e) => setForm({ ...form, dayOfWeek: e.target.value })}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
        >
          {[1, 2, 3, 4, 5, 6, 7].map((d) => (
            <option key={d} value={d}>{DAY_NAMES[d]}</option>
          ))}
        </select>

        <input
          type="time"
          required
          aria-label="Start time"
          value={form.startTime}
          onChange={(e) => setForm({ ...form, startTime: e.target.value })}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <input
          type="time"
          required
          aria-label="End time"
          value={form.endTime}
          onChange={(e) => setForm({ ...form, endTime: e.target.value })}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <input
          type="date"
          required
          aria-label="Valid from"
          value={form.validFrom}
          onChange={(e) => setForm({ ...form, validFrom: e.target.value })}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <div className="flex gap-2">
          <input
            type="date"
            required
            aria-label="Valid to"
            value={form.validTo}
            onChange={(e) => setForm({ ...form, validTo: e.target.value })}
            className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <button
            type="submit"
            disabled={createMut.isPending}
            className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
          >
            Add
          </button>
        </div>
      </form>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 xl:grid-cols-7 gap-3">
        {[1, 2, 3, 4, 5, 6, 7].map((day) => {
          const daySlots = slots
            .filter((s) => s.dayOfWeek === day)
            .sort((a, b) => a.startTime.localeCompare(b.startTime));
          return (
            <div key={day} className="rounded-xl border border-slate-200 bg-white p-3 shadow-sm space-y-2">
              <h2 className="text-xs font-bold uppercase tracking-wider text-slate-600 border-b border-slate-100 pb-2">
                {DAY_NAMES[day]}
              </h2>
              {daySlots.length === 0 ? (
                <p className="text-xs text-slate-400 py-4 text-center">No slots</p>
              ) : (
                daySlots.map((slot) => (
                  <div key={slot.id} className="rounded-lg border border-slate-200 bg-slate-50 p-2.5 text-xs space-y-1">
                    <div className="flex items-start justify-between gap-1">
                      <span className="font-bold text-slate-900">{slot.subjectCode}</span>
                      <button
                        type="button"
                        onClick={() => deleteMut.mutate(slot.id)}
                        aria-label="Deactivate slot"
                        className="text-rose-500 hover:text-rose-700"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                    <p className="text-slate-700">
                      {formatTime(slot.startTime)}–{formatTime(slot.endTime)}
                    </p>
                    <p className="text-slate-500">{slot.departmentCode}-{slot.sectionName} · {slot.roomName}</p>
                    <p className="text-slate-500 truncate">{slot.facultyName}</p>
                  </div>
                ))
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
}
