import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Trash2 } from "lucide-react";
import { catalogApi } from "../../api/endpoints";
import { DataTable } from "../../components/DataTable";
import { useToast } from "../../components/ToastProvider";
import { extractApiError } from "../../utils/format";

const TABS = ["departments", "terms", "sections", "subjects", "rooms", "offerings"];

export function AdminCatalogPage() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const [tab, setTab] = useState("departments");

  const depts = useQuery({ queryKey: ["catalog", "departments"], queryFn: () => catalogApi.listDepartments() });
  const terms = useQuery({ queryKey: ["catalog", "terms"], queryFn: () => catalogApi.listTerms() });
  const sections = useQuery({ queryKey: ["catalog", "sections"], queryFn: () => catalogApi.listSections() });
  const subjects = useQuery({ queryKey: ["catalog", "subjects"], queryFn: () => catalogApi.listSubjects() });
  const rooms = useQuery({ queryKey: ["catalog", "rooms"], queryFn: () => catalogApi.listRooms() });
  const offerings = useQuery({ queryKey: ["catalog", "offerings"], queryFn: () => catalogApi.listOfferings() });

  const [deptForm, setDeptForm] = useState({ code: "", name: "" });
  const [termForm, setTermForm] = useState({ name: "", startDate: "", endDate: "", current: true });
  const [secForm, setSecForm] = useState({ departmentId: "", name: "", year: "1", termId: "" });
  const [subjForm, setSubjForm] = useState({ code: "", name: "", departmentId: "", credits: "3" });
  const [roomForm, setRoomForm] = useState({ name: "", building: "", latitude: "", longitude: "", geofenceRadiusM: "100" });
  const [offForm, setOffForm] = useState({ subjectId: "", sectionId: "", termId: "" });

  const refreshAll = () => queryClient.invalidateQueries({ queryKey: ["catalog"] });

  const makeCreateMut = (fn, label, reset) =>
    useMutation({
      mutationFn: fn,
      onSuccess: () => {
        toast.success(`${label} created`);
        reset();
        refreshAll();
      },
      onError: (err) => toast.error(extractApiError(err))
    });

  const makeDeleteMut = (fn, label) =>
    useMutation({
      mutationFn: fn,
      onSuccess: () => {
        toast.info(`${label} deleted`);
        refreshAll();
      },
      onError: (err) => toast.error(extractApiError(err))
    });

  const createDept = makeCreateMut(catalogApi.createDepartment, "Department", () => setDeptForm({ code: "", name: "" }));
  const delDept = makeDeleteMut(catalogApi.deleteDepartment, "Department");

  const createTerm = makeCreateMut(catalogApi.createTerm, "Academic term", () =>
    setTermForm({ name: "", startDate: "", endDate: "", current: false })
  );
  const delTerm = makeDeleteMut(catalogApi.deleteTerm, "Academic term");

  const createSec = makeCreateMut(
    (v) => catalogApi.createSection({ ...v, departmentId: Number(v.departmentId), year: Number(v.year), termId: Number(v.termId) }),
    "Section",
    () => setSecForm({ departmentId: "", name: "", year: "1", termId: "" })
  );
  const delSec = makeDeleteMut(catalogApi.deleteSection, "Section");

  const createSubj = makeCreateMut(
    (v) => catalogApi.createSubject({ ...v, departmentId: Number(v.departmentId), credits: Number(v.credits) }),
    "Subject",
    () => setSubjForm({ code: "", name: "", departmentId: "", credits: "3" })
  );
  const delSubj = makeDeleteMut(catalogApi.deleteSubject, "Subject");

  const createRoom = makeCreateMut(
    (v) =>
      catalogApi.createRoom({
        name: v.name,
        building: v.building,
        latitude: v.latitude ? Number(v.latitude) : null,
        longitude: v.longitude ? Number(v.longitude) : null,
        geofenceRadiusM: Number(v.geofenceRadiusM || 100)
      }),
    "Room",
    () => setRoomForm({ name: "", building: "", latitude: "", longitude: "", geofenceRadiusM: "100" })
  );
  const delRoom = makeDeleteMut(catalogApi.deleteRoom, "Room");

  const createOff = makeCreateMut(
    (v) =>
      catalogApi.createOffering({
        subjectId: Number(v.subjectId),
        sectionId: Number(v.sectionId),
        termId: Number(v.termId)
      }),
    "Course offering",
    () => setOffForm({ subjectId: "", sectionId: "", termId: "" })
  );
  const delOff = makeDeleteMut(catalogApi.deleteOffering, "Course offering");

  const delBtn = (onClick) => (
    <button type="button" onClick={onClick} aria-label="Delete" className="text-rose-600 hover:text-rose-800">
      <Trash2 className="h-4 w-4" />
    </button>
  );

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Academic Catalog</h1>
        <p className="text-sm text-slate-500">Manage departments, academic terms, sections, subjects, rooms, and course offerings.</p>
      </div>

      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-2" role="tablist">
        {TABS.map((t) => (
          <button
            key={t}
            type="button"
            role="tab"
            aria-selected={tab === t}
            onClick={() => setTab(t)}
            className={`rounded-lg px-3.5 py-2 text-xs font-semibold uppercase tracking-wide ${
              tab === t ? "bg-blue-600 text-white" : "bg-white border border-slate-200 text-slate-700 hover:bg-slate-50"
            }`}
          >
            {t}
          </button>
        ))}
      </div>

      {tab === "departments" && (
        <div className="space-y-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createDept.mutate(deptForm);
            }}
            className="flex flex-wrap gap-3 rounded-xl border border-slate-200 bg-white p-4"
          >
            <input
              required
              placeholder="Code (e.g. CSE)"
              value={deptForm.code}
              onChange={(e) => setDeptForm({ ...deptForm, code: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              placeholder="Department Name"
              value={deptForm.name}
              onChange={(e) => setDeptForm({ ...deptForm, name: e.target.value })}
              className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <button type="submit" className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white">
              Add Department
            </button>
          </form>
          <DataTable
            columns={[
              { key: "code", header: "Code" },
              { key: "name", header: "Name" },
              { key: "act", header: "", render: (r) => delBtn(() => delDept.mutate(r.id)) }
            ]}
            rows={depts.data?.content || []}
            loading={depts.isLoading}
          />
        </div>
      )}

      {tab === "terms" && (
        <div className="space-y-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createTerm.mutate(termForm);
            }}
            className="flex flex-wrap items-center gap-3 rounded-xl border border-slate-200 bg-white p-4"
          >
            <input
              required
              placeholder="Term Name (e.g. 2026-27 ODD)"
              value={termForm.name}
              onChange={(e) => setTermForm({ ...termForm, name: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              type="date"
              aria-label="Start date"
              value={termForm.startDate}
              onChange={(e) => setTermForm({ ...termForm, startDate: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              type="date"
              aria-label="End date"
              value={termForm.endDate}
              onChange={(e) => setTermForm({ ...termForm, endDate: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <label className="flex items-center gap-1.5 text-sm">
              <input
                type="checkbox"
                checked={termForm.current}
                onChange={(e) => setTermForm({ ...termForm, current: e.target.checked })}
              />
              Current
            </label>
            <button type="submit" className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white">
              Add Term
            </button>
          </form>
          <DataTable
            columns={[
              { key: "name", header: "Term" },
              { key: "startDate", header: "Start" },
              { key: "endDate", header: "End" },
              { key: "current", header: "Current", render: (r) => (r.current ? "YES" : "NO") },
              { key: "act", header: "", render: (r) => delBtn(() => delTerm.mutate(r.id)) }
            ]}
            rows={terms.data?.content || []}
            loading={terms.isLoading}
          />
        </div>
      )}

      {tab === "sections" && (
        <div className="space-y-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createSec.mutate(secForm);
            }}
            className="flex flex-wrap gap-3 rounded-xl border border-slate-200 bg-white p-4"
          >
            <select
              required
              value={secForm.departmentId}
              onChange={(e) => setSecForm({ ...secForm, departmentId: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="">Department</option>
              {(depts.data?.content || []).map((d) => (
                <option key={d.id} value={d.id}>{d.code}</option>
              ))}
            </select>
            <input
              required
              placeholder="Section (e.g. A)"
              value={secForm.name}
              onChange={(e) => setSecForm({ ...secForm, name: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              type="number"
              min={1}
              max={6}
              value={secForm.year}
              onChange={(e) => setSecForm({ ...secForm, year: e.target.value })}
              className="w-24 rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <select
              required
              value={secForm.termId}
              onChange={(e) => setSecForm({ ...secForm, termId: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="">Academic Term</option>
              {(terms.data?.content || []).map((t) => (
                <option key={t.id} value={t.id}>{t.name}</option>
              ))}
            </select>
            <button type="submit" className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white">
              Add Section
            </button>
          </form>
          <DataTable
            columns={[
              { key: "departmentCode", header: "Dept" },
              { key: "name", header: "Section" },
              { key: "year", header: "Year" },
              { key: "termName", header: "Term" },
              { key: "act", header: "", render: (r) => delBtn(() => delSec.mutate(r.id)) }
            ]}
            rows={sections.data?.content || []}
            loading={sections.isLoading}
          />
        </div>
      )}

      {tab === "subjects" && (
        <div className="space-y-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createSubj.mutate(subjForm);
            }}
            className="flex flex-wrap gap-3 rounded-xl border border-slate-200 bg-white p-4"
          >
            <input
              required
              placeholder="Code (e.g. CS301)"
              value={subjForm.code}
              onChange={(e) => setSubjForm({ ...subjForm, code: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              placeholder="Subject Name"
              value={subjForm.name}
              onChange={(e) => setSubjForm({ ...subjForm, name: e.target.value })}
              className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <select
              required
              value={subjForm.departmentId}
              onChange={(e) => setSubjForm({ ...subjForm, departmentId: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="">Department</option>
              {(depts.data?.content || []).map((d) => (
                <option key={d.id} value={d.id}>{d.code}</option>
              ))}
            </select>
            <input
              required
              type="number"
              min={1}
              max={10}
              value={subjForm.credits}
              onChange={(e) => setSubjForm({ ...subjForm, credits: e.target.value })}
              className="w-24 rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <button type="submit" className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white">
              Add Subject
            </button>
          </form>
          <DataTable
            columns={[
              { key: "code", header: "Code" },
              { key: "name", header: "Name" },
              { key: "departmentCode", header: "Dept" },
              { key: "credits", header: "Credits" },
              { key: "act", header: "", render: (r) => delBtn(() => delSubj.mutate(r.id)) }
            ]}
            rows={subjects.data?.content || []}
            loading={subjects.isLoading}
          />
        </div>
      )}

      {tab === "rooms" && (
        <div className="space-y-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createRoom.mutate(roomForm);
            }}
            className="flex flex-wrap gap-3 rounded-xl border border-slate-200 bg-white p-4"
          >
            <input
              required
              placeholder="Room Name"
              value={roomForm.name}
              onChange={(e) => setRoomForm({ ...roomForm, name: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              placeholder="Building"
              value={roomForm.building}
              onChange={(e) => setRoomForm({ ...roomForm, building: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              placeholder="Latitude (optional)"
              value={roomForm.latitude}
              onChange={(e) => setRoomForm({ ...roomForm, latitude: e.target.value })}
              className="w-36 rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              placeholder="Longitude (optional)"
              value={roomForm.longitude}
              onChange={(e) => setRoomForm({ ...roomForm, longitude: e.target.value })}
              className="w-36 rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              min={10}
              placeholder="Radius (m)"
              value={roomForm.geofenceRadiusM}
              onChange={(e) => setRoomForm({ ...roomForm, geofenceRadiusM: e.target.value })}
              className="w-28 rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <button type="submit" className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white">
              Add Room
            </button>
          </form>
          <DataTable
            columns={[
              { key: "name", header: "Room" },
              { key: "building", header: "Building" },
              { key: "latitude", header: "Lat", render: (r) => r.latitude ?? "—" },
              { key: "longitude", header: "Lon", render: (r) => r.longitude ?? "—" },
              { key: "geofenceRadiusM", header: "Radius (m)" },
              { key: "act", header: "", render: (r) => delBtn(() => delRoom.mutate(r.id)) }
            ]}
            rows={rooms.data?.content || []}
            loading={rooms.isLoading}
          />
        </div>
      )}

      {tab === "offerings" && (
        <div className="space-y-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createOff.mutate(offForm);
            }}
            className="flex flex-wrap gap-3 rounded-xl border border-slate-200 bg-white p-4"
          >
            <select
              required
              value={offForm.subjectId}
              onChange={(e) => setOffForm({ ...offForm, subjectId: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="">Subject</option>
              {(subjects.data?.content || []).map((s) => (
                <option key={s.id} value={s.id}>{s.code} — {s.name}</option>
              ))}
            </select>
            <select
              required
              value={offForm.sectionId}
              onChange={(e) => setOffForm({ ...offForm, sectionId: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="">Section</option>
              {(sections.data?.content || []).map((s) => (
                <option key={s.id} value={s.id}>{s.departmentCode}-{s.name} (Yr {s.year})</option>
              ))}
            </select>
            <select
              required
              value={offForm.termId}
              onChange={(e) => setOffForm({ ...offForm, termId: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="">Term</option>
              {(terms.data?.content || []).map((t) => (
                <option key={t.id} value={t.id}>{t.name}</option>
              ))}
            </select>
            <button type="submit" className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white">
              Create Offering
            </button>
          </form>
          <DataTable
            columns={[
              { key: "id", header: "ID" },
              { key: "subjectCode", header: "Subject", render: (r) => `${r.subjectCode} — ${r.subjectName}` },
              { key: "section", header: "Section", render: (r) => `${r.departmentCode}-${r.sectionName} (Yr ${r.year})` },
              { key: "termName", header: "Term" },
              { key: "act", header: "", render: (r) => delBtn(() => delOff.mutate(r.id)) }
            ]}
            rows={offerings.data?.content || []}
            loading={offerings.isLoading}
          />
        </div>
      )}
    </div>
  );
}
