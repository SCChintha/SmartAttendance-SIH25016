import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Download } from "lucide-react";
import { catalogApi, exportApi } from "../../api/endpoints";
import { useToast } from "../../components/ToastProvider";
import { downloadBlob, extractApiError } from "../../utils/format";

export function AdminExportsPage() {
  const toast = useToast();
  const offeringsQuery = useQuery({ queryKey: ["catalog", "offerings"], queryFn: () => catalogApi.listOfferings() });
  const offerings = offeringsQuery.data?.content || [];

  const [offeringId, setOfferingId] = useState("");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");
  const [studentId, setStudentId] = useState("");
  const [threshold, setThreshold] = useState("75");

  const runExport = async (fn, filename) => {
    try {
      const blob = await fn();
      downloadBlob(blob, filename);
      toast.success(`Downloaded ${filename}`);
    } catch (err) {
      toast.error(extractApiError(err, "Export failed"));
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Reports & Exports</h1>
        <p className="text-sm text-slate-500">All exports are recorded in the tamper-evident audit log.</p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
          <h2 className="text-base font-semibold text-slate-900">Offering Attendance</h2>
          <select
            aria-label="Course offering"
            value={offeringId}
            onChange={(e) => setOfferingId(e.target.value)}
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">Select offering</option>
            {offerings.map((o) => (
              <option key={o.id} value={o.id}>
                {o.subjectCode} ({o.departmentCode}-{o.sectionName})
              </option>
            ))}
          </select>
          <div className="grid grid-cols-2 gap-2">
            <input type="date" aria-label="From date" value={fromDate} onChange={(e) => setFromDate(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs" />
            <input type="date" aria-label="To date" value={toDate} onChange={(e) => setToDate(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs" />
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={!offeringId}
              onClick={() => runExport(() => exportApi.attendance(offeringId, "csv", fromDate, toDate), `offering-${offeringId}.csv`)}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold"
            >
              <Download className="h-3.5 w-3.5" /> CSV
            </button>
            <button
              type="button"
              disabled={!offeringId}
              onClick={() => runExport(() => exportApi.attendance(offeringId, "xlsx", fromDate, toDate), `offering-${offeringId}.xlsx`)}
              className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white"
            >
              <Download className="h-3.5 w-3.5" /> XLSX
            </button>
          </div>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
          <h2 className="text-base font-semibold text-slate-900">Student Attendance Report</h2>
          <input
            type="number"
            min={1}
            placeholder="Student ID or User ID"
            value={studentId}
            onChange={(e) => setStudentId(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <div className="flex gap-2">
            <button
              type="button"
              disabled={!studentId}
              onClick={() => runExport(() => exportApi.student(studentId, "csv"), `student-${studentId}.csv`)}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold"
            >
              <Download className="h-3.5 w-3.5" /> CSV
            </button>
            <button
              type="button"
              disabled={!studentId}
              onClick={() => runExport(() => exportApi.student(studentId, "xlsx"), `student-${studentId}.xlsx`)}
              className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white"
            >
              <Download className="h-3.5 w-3.5" /> XLSX
            </button>
          </div>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
          <h2 className="text-base font-semibold text-slate-900">Shortage Report</h2>
          <input
            type="number"
            min={1}
            max={100}
            value={threshold}
            onChange={(e) => setThreshold(e.target.value)}
            placeholder="Threshold %"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => runExport(() => exportApi.shortage(threshold, "csv"), `shortage-${threshold}.csv`)}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold"
            >
              <Download className="h-3.5 w-3.5" /> CSV
            </button>
            <button
              type="button"
              onClick={() => runExport(() => exportApi.shortage(threshold, "xlsx"), `shortage-${threshold}.xlsx`)}
              className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white"
            >
              <Download className="h-3.5 w-3.5" /> XLSX
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
