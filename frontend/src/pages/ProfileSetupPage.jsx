import { useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { catalogApi, profileApi } from "../api/endpoints";
import { useAuth } from "../auth/AuthContext";
import { homeRouteFor } from "../components/RouteGuards";
import { useToast } from "../components/ToastProvider";
import { extractApiError } from "../utils/format";

export function ProfileSetupPage() {
  const { user, refreshMe, logout } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();

  const isStudent = user?.role === "STUDENT";
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");

  const [departmentId, setDepartmentId] = useState("");
  const [sectionId, setSectionId] = useState("");
  const [year, setYear] = useState("1");
  const [rollNumber, setRollNumber] = useState("");
  const [employeeId, setEmployeeId] = useState("");
  const [designation, setDesignation] = useState("Assistant Professor");
  const [phone, setPhone] = useState("");
  const [selectedOfferings, setSelectedOfferings] = useState([]);

  const deptsQuery = useQuery({
    queryKey: ["catalog", "departments"],
    queryFn: () => catalogApi.listDepartments({ page: 0, size: 100 })
  });
  const sectionsQuery = useQuery({
    queryKey: ["catalog", "sections"],
    queryFn: () => catalogApi.listSections({ page: 0, size: 200 })
  });
  const offeringsQuery = useQuery({
    queryKey: ["catalog", "offerings"],
    queryFn: () => catalogApi.listOfferings({ page: 0, size: 200 })
  });

  const departments = deptsQuery.data?.content || [];
  const allSections = sectionsQuery.data?.content || [];
  const allOfferings = offeringsQuery.data?.content || [];

  const filteredSections = useMemo(() => {
    if (!departmentId) return allSections;
    return allSections.filter((s) => String(s.departmentId) === String(departmentId));
  }, [allSections, departmentId]);

  const availableOfferings = useMemo(() => {
    if (isStudent) {
      if (!sectionId) return [];
      return allOfferings.filter((o) => String(o.sectionId) === String(sectionId));
    }
    if (!departmentId) return allOfferings;
    return allOfferings.filter((o) => String(o.departmentId) === String(departmentId));
  }, [allOfferings, isStudent, sectionId, departmentId]);

  const toggleOffering = (id) => {
    setSelectedOfferings((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setSubmitting(true);
    try {
      if (isStudent) {
        await profileApi.saveStudent({
          rollNumber,
          departmentId: Number(departmentId),
          sectionId: Number(sectionId),
          year: Number(year),
          phone,
          offeringIds: selectedOfferings
        });
      } else {
        await profileApi.saveFaculty({
          employeeId,
          departmentId: Number(departmentId),
          designation,
          phone,
          offeringIds: selectedOfferings
        });
      }
      const updated = await refreshMe();
      toast.success("Profile completed");
      navigate(homeRouteFor(updated), { replace: true });
    } catch (err) {
      setError(extractApiError(err, "Failed to save profile"));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-100 py-10 px-4">
      <div className="mx-auto max-w-2xl rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">Complete Your Profile</h1>
            <p className="mt-1 text-sm text-slate-500">
              {isStudent
                ? "Enter your academic details and select your section subjects to enroll."
                : "Enter your faculty credentials and request mappings to course offerings."}
            </p>
          </div>
          <button
            type="button"
            onClick={logout}
            className="text-xs font-semibold text-slate-600 hover:text-slate-900"
          >
            Sign out
          </button>
        </div>

        {error && (
          <div role="alert" className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2.5 text-sm text-rose-800">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-6 space-y-5">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {isStudent ? (
              <div>
                <label htmlFor="roll-number" className="block text-sm font-medium text-slate-700">
                  Roll Number
                </label>
                <input
                  id="roll-number"
                  required
                  value={rollNumber}
                  onChange={(e) => setRollNumber(e.target.value)}
                  placeholder="e.g. 23CS001"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            ) : (
              <div>
                <label htmlFor="employee-id" className="block text-sm font-medium text-slate-700">
                  Employee ID
                </label>
                <input
                  id="employee-id"
                  required
                  value={employeeId}
                  onChange={(e) => setEmployeeId(e.target.value)}
                  placeholder="e.g. EMP1001"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            )}

            <div>
              <label htmlFor="phone" className="block text-sm font-medium text-slate-700">
                Phone
              </label>
              <input
                id="phone"
                required
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="9876543210"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label htmlFor="department" className="block text-sm font-medium text-slate-700">
                Department
              </label>
              <select
                id="department"
                required
                value={departmentId}
                onChange={(e) => {
                  setDepartmentId(e.target.value);
                  setSectionId("");
                  setSelectedOfferings([]);
                }}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                <option value="">Select department</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.code} — {d.name}
                  </option>
                ))}
              </select>
            </div>

            {isStudent ? (
              <>
                <div>
                  <label htmlFor="section" className="block text-sm font-medium text-slate-700">
                    Section
                  </label>
                  <select
                    id="section"
                    required
                    value={sectionId}
                    onChange={(e) => {
                      const sec = allSections.find((s) => String(s.id) === e.target.value);
                      setSectionId(e.target.value);
                      if (sec) setYear(String(sec.year));
                      setSelectedOfferings([]);
                    }}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
                  >
                    <option value="">Select section</option>
                    {filteredSections.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.departmentCode}-{s.name} (Year {s.year}, {s.termName})
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="year" className="block text-sm font-medium text-slate-700">
                    Year
                  </label>
                  <input
                    id="year"
                    type="number"
                    min={1}
                    max={6}
                    required
                    value={year}
                    onChange={(e) => setYear(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </>
            ) : (
              <div>
                <label htmlFor="designation" className="block text-sm font-medium text-slate-700">
                  Designation
                </label>
                <input
                  id="designation"
                  required
                  value={designation}
                  onChange={(e) => setDesignation(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            )}
          </div>

          <div>
            <p className="text-sm font-medium text-slate-700 mb-2">
              {isStudent ? "Select Subjects to Enroll" : "Request Course Offerings (requires Admin approval)"}
            </p>
            {availableOfferings.length === 0 ? (
              <p className="rounded-lg border border-dashed border-slate-300 p-4 text-xs text-slate-500">
                {isStudent && !sectionId
                  ? "Select a section above to view available course offerings."
                  : "No offerings available yet."}
              </p>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 max-h-56 overflow-y-auto rounded-lg border border-slate-200 p-3">
                {availableOfferings.map((off) => {
                  const checked = selectedOfferings.includes(off.id);
                  return (
                    <label
                      key={off.id}
                      className={`flex items-start gap-2.5 rounded-lg border p-2.5 text-sm cursor-pointer ${
                        checked ? "border-blue-500 bg-blue-50" : "border-slate-200 hover:bg-slate-50"
                      }`}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() => toggleOffering(off.id)}
                        className="mt-1"
                      />
                      <div>
                        <p className="font-semibold text-slate-900">
                          {off.subjectCode} — {off.subjectName}
                        </p>
                        <p className="text-xs text-slate-500">
                          {off.departmentCode}-{off.sectionName} · {off.termName}
                        </p>
                      </div>
                    </label>
                  );
                })}
              </div>
            )}
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {submitting ? "Saving..." : "Save & Continue"}
          </button>
        </form>
      </div>
    </div>
  );
}
