import { useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { Upload } from "lucide-react";
import { adminApi } from "../../api/endpoints";
import { useToast } from "../../components/ToastProvider";
import { extractApiError } from "../../utils/format";

export function AdminImportsPage() {
  const toast = useToast();
  const [studentFile, setStudentFile] = useState(null);
  const [timetableFile, setTimetableFile] = useState(null);
  const [result, setResult] = useState(null);

  const studentMut = useMutation({
    mutationFn: (f) => adminApi.importStudents(f),
    onSuccess: (res) => {
      setResult({ kind: "Students", ...res });
      toast.success(`Imported ${res.createdCount} students`);
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const timetableMut = useMutation({
    mutationFn: (f) => adminApi.importTimetable(f),
    onSuccess: (res) => {
      setResult({ kind: "Timetable", ...res });
      toast.success(`Imported ${res.createdCount} timetable slots`);
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">CSV Imports</h1>
        <p className="text-sm text-slate-500">Bulk import students or timetable slots with validation.</p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (studentFile) studentMut.mutate(studentFile);
          }}
          className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm space-y-4"
        >
          <h2 className="text-base font-semibold text-slate-900">Import Students CSV</h2>
          <p className="text-xs text-slate-500 font-mono">
            Columns: email,fullName,password,rollNumber,departmentCode,sectionName,year,phone
          </p>
          <input
            type="file"
            accept=".csv,text/csv"
            required
            onChange={(e) => setStudentFile(e.target.files?.[0] || null)}
            className="block w-full text-sm text-slate-600"
          />
          <button
            type="submit"
            disabled={!studentFile || studentMut.isPending}
            className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            <Upload className="h-4 w-4" />
            {studentMut.isPending ? "Importing..." : "Upload Students CSV"}
          </button>
        </form>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (timetableFile) timetableMut.mutate(timetableFile);
          }}
          className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm space-y-4"
        >
          <h2 className="text-base font-semibold text-slate-900">Import Timetable CSV</h2>
          <p className="text-xs text-slate-500 font-mono">
            Columns: offeringId,facultyEmployeeId,roomName,dayOfWeek,startTime,endTime,validFrom,validTo
          </p>
          <input
            type="file"
            accept=".csv,text/csv"
            required
            onChange={(e) => setTimetableFile(e.target.files?.[0] || null)}
            className="block w-full text-sm text-slate-600"
          />
          <button
            type="submit"
            disabled={!timetableFile || timetableMut.isPending}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
          >
            <Upload className="h-4 w-4" />
            {timetableMut.isPending ? "Importing..." : "Upload Timetable CSV"}
          </button>
        </form>
      </div>

      {result && (
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm space-y-2">
          <h3 className="font-semibold text-slate-900">{result.kind} Import Summary</h3>
          <p className="text-sm text-slate-700">
            Total: {result.totalRows} · Created: <strong>{result.createdCount}</strong> · Skipped: {result.skippedCount}
          </p>
          {result.errors?.length > 0 && (
            <ul className="list-disc pl-5 text-xs text-rose-700 space-y-1 max-h-48 overflow-y-auto">
              {result.errors.map((err, i) => (
                <li key={i}>{err}</li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
