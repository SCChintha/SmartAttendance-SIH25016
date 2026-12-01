import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

export function homeRouteFor(user) {
  if (!user) return "/login";
  if (user.status === "PENDING_PROFILE") return "/profile-setup";
  if (user.role === "ADMIN") return "/admin";
  if (user.role === "FACULTY") return "/faculty";
  return "/student";
}

function FullPageSpinner() {
  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50">
      <div className="h-8 w-8 animate-spin rounded-full border-4 border-blue-600 border-t-transparent" />
    </div>
  );
}

export function GuestOnly() {
  const { user, initializing } = useAuth();
  if (initializing) return <FullPageSpinner />;
  if (user) return <Navigate to={homeRouteFor(user)} replace />;
  return <Outlet />;
}

export function RequireAuth({ allowPendingProfile = false }) {
  const { user, initializing } = useAuth();
  if (initializing) return <FullPageSpinner />;
  if (!user) return <Navigate to="/login" replace />;
  if (user.status === "PENDING_PROFILE" && !allowPendingProfile) {
    return <Navigate to="/profile-setup" replace />;
  }
  return <Outlet />;
}

export function RequireRole({ roles }) {
  const { user, initializing } = useAuth();
  if (initializing) return <FullPageSpinner />;
  if (!user) return <Navigate to="/login" replace />;
  if (user.status === "PENDING_PROFILE") return <Navigate to="/profile-setup" replace />;
  if (!roles.includes(user.role)) return <Navigate to={homeRouteFor(user)} replace />;
  return <Outlet />;
}
