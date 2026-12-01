import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ShieldPlus, Smartphone } from "lucide-react";
import { adminApi } from "../../api/endpoints";
import { DataTable } from "../../components/DataTable";
import { ConfirmDialog } from "../../components/ConfirmDialog";
import { ErrorBanner } from "../../components/StateBlocks";
import { useToast } from "../../components/ToastProvider";
import { extractApiError, formatDateTime } from "../../utils/format";

export function AdminUsersPage() {
  const toast = useToast();
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [role, setRole] = useState("");
  const [status, setStatus] = useState("");
  const [q, setQ] = useState("");
  const [confirmUser, setConfirmUser] = useState(null);
  const [adminModalOpen, setAdminModalOpen] = useState(false);
  const [adminForm, setAdminForm] = useState({ fullName: "", email: "", password: "" });
  const [resetStudentId, setResetStudentId] = useState("");

  const usersQuery = useQuery({
    queryKey: ["admin", "users", page, role, status, q],
    queryFn: () =>
      adminApi.listUsers({
        page,
        size: 15,
        ...(role ? { role } : {}),
        ...(status ? { status } : {}),
        ...(q ? { q } : {})
      })
  });

  const statusMut = useMutation({
    mutationFn: ({ id, nextStatus }) => adminApi.updateUserStatus(id, nextStatus),
    onSuccess: () => {
      toast.success("User status updated");
      setConfirmUser(null);
      queryClient.invalidateQueries({ queryKey: ["admin", "users"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const createAdminMut = useMutation({
    mutationFn: (payload) => adminApi.createAdmin(payload),
    onSuccess: () => {
      toast.success("Administrator created");
      setAdminModalOpen(false);
      setAdminForm({ fullName: "", email: "", password: "" });
      queryClient.invalidateQueries({ queryKey: ["admin", "users"] });
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  const resetDeviceMut = useMutation({
    mutationFn: (studentId) => adminApi.resetDevice(Number(studentId)),
    onSuccess: () => {
      toast.success("Student active device reset");
      setResetStudentId("");
    },
    onError: (err) => toast.error(extractApiError(err))
  });

  if (usersQuery.isError) {
    return <ErrorBanner message={extractApiError(usersQuery.error)} onRetry={() => usersQuery.refetch()} />;
  }

  const data = usersQuery.data;

  const columns = [
    { key: "id", header: "ID" },
    { key: "fullName", header: "Name" },
    { key: "email", header: "Email" },
    { key: "role", header: "Role" },
    {
      key: "status",
      header: "Status",
      render: (u) => (
        <span
          className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
            u.status === "ACTIVE"
              ? "bg-emerald-100 text-emerald-800"
              : u.status === "DISABLED"
                ? "bg-rose-100 text-rose-800"
                : "bg-amber-100 text-amber-800"
          }`}
        >
          {u.status}
        </span>
      )
    },
    { key: "lastLoginAt", header: "Last Login", render: (u) => formatDateTime(u.lastLoginAt) },
    {
      key: "actions",
      header: "Action",
      render: (u) =>
        u.status === "DISABLED" ? (
          <button
            type="button"
            onClick={() => setConfirmUser({ user: u, nextStatus: "ACTIVE" })}
            className="rounded-md bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
          >
            Enable
          </button>
        ) : (
          <button
            type="button"
            onClick={() => setConfirmUser({ user: u, nextStatus: "DISABLED" })}
            className="rounded-md border border-rose-300 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
          >
            Disable
          </button>
        )
    }
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Users & Device Management</h1>
          <p className="text-sm text-slate-500">Enable/disable accounts, create admins, or reset registered student devices.</p>
        </div>
        <button
          type="button"
          onClick={() => setAdminModalOpen(true)}
          className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
        >
          <ShieldPlus className="h-4 w-4" />
          New Admin
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-4 gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <input
          type="search"
          aria-label="Search users"
          value={q}
          onChange={(e) => {
            setQ(e.target.value);
            setPage(0);
          }}
          placeholder="Search name or email..."
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <select
          aria-label="Filter by role"
          value={role}
          onChange={(e) => {
            setRole(e.target.value);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
        >
          <option value="">All Roles</option>
          <option value="STUDENT">STUDENT</option>
          <option value="FACULTY">FACULTY</option>
          <option value="ADMIN">ADMIN</option>
        </select>
        <select
          aria-label="Filter by status"
          value={status}
          onChange={(e) => {
            setStatus(e.target.value);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
        >
          <option value="">All Statuses</option>
          <option value="ACTIVE">ACTIVE</option>
          <option value="PENDING_PROFILE">PENDING_PROFILE</option>
          <option value="DISABLED">DISABLED</option>
        </select>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (resetStudentId) resetDeviceMut.mutate(resetStudentId);
          }}
          className="flex gap-2"
        >
          <input
            type="number"
            min={1}
            aria-label="Student Profile ID for device reset"
            value={resetStudentId}
            onChange={(e) => setResetStudentId(e.target.value)}
            placeholder="Student ID"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <button
            type="submit"
            disabled={!resetStudentId || resetDeviceMut.isPending}
            className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-3 py-2 text-xs font-semibold text-white hover:bg-slate-800 shrink-0"
          >
            <Smartphone className="h-3.5 w-3.5" />
            Reset Device
          </button>
        </form>
      </div>

      <DataTable
        columns={columns}
        rows={data?.content || []}
        loading={usersQuery.isLoading}
        page={data?.number || 0}
        totalPages={data?.totalPages || 1}
        totalElements={data?.totalElements}
        onPageChange={setPage}
      />

      <ConfirmDialog
        open={Boolean(confirmUser)}
        title={confirmUser?.nextStatus === "DISABLED" ? "Disable user account?" : "Enable user account?"}
        message={`Change status of ${confirmUser?.user?.email} to ${confirmUser?.nextStatus}?`}
        confirmLabel={confirmUser?.nextStatus === "DISABLED" ? "Disable" : "Enable"}
        confirmTone={confirmUser?.nextStatus === "DISABLED" ? "danger" : "primary"}
        loading={statusMut.isPending}
        onCancel={() => setConfirmUser(null)}
        onConfirm={() =>
          statusMut.mutate({ id: confirmUser.user.id, nextStatus: confirmUser.nextStatus })
        }
      />

      {adminModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4" role="dialog" aria-modal="true">
          <div className="w-full max-w-md rounded-xl bg-white p-6 shadow-xl space-y-4">
            <h2 className="text-lg font-semibold text-slate-900">Create New Administrator</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                createAdminMut.mutate(adminForm);
              }}
              className="space-y-3"
            >
              <div>
                <label htmlFor="adm-name" className="block text-sm font-medium text-slate-700">Full Name</label>
                <input
                  id="adm-name"
                  required
                  value={adminForm.fullName}
                  onChange={(e) => setAdminForm({ ...adminForm, fullName: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="adm-email" className="block text-sm font-medium text-slate-700">Email</label>
                <input
                  id="adm-email"
                  type="email"
                  required
                  value={adminForm.email}
                  onChange={(e) => setAdminForm({ ...adminForm, email: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="adm-pass" className="block text-sm font-medium text-slate-700">Password (8+ chars, letter + digit)</label>
                <input
                  id="adm-pass"
                  type="password"
                  required
                  value={adminForm.password}
                  onChange={(e) => setAdminForm({ ...adminForm, password: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setAdminModalOpen(false)}
                  className="rounded-lg border border-slate-300 px-4 py-2 text-sm"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createAdminMut.isPending}
                  className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white"
                >
                  {createAdminMut.isPending ? "Creating..." : "Create Admin"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
