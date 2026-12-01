import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AuthProvider, useAuth } from "./auth/AuthContext";
import { ToastProvider } from "./components/ToastProvider";
import { GuestOnly, homeRouteFor, RequireAuth, RequireRole } from "./components/RouteGuards";
import { AppLayout } from "./components/AppLayout";

import { LoginPage } from "./pages/LoginPage";
import { SignupPage } from "./pages/SignupPage";
import { ProfileSetupPage } from "./pages/ProfileSetupPage";

import { StudentDashboardPage } from "./pages/student/StudentDashboardPage";
import { MarkAttendancePage } from "./pages/student/MarkAttendancePage";
import { SubjectDetailPage } from "./pages/student/SubjectDetailPage";
import { StudentAlertsPage } from "./pages/student/StudentAlertsPage";

import { FacultyDashboardPage } from "./pages/faculty/FacultyDashboardPage";
import { FacultyMappingsPage } from "./pages/faculty/FacultyMappingsPage";
import { SessionControlPage } from "./pages/faculty/SessionControlPage";
import { FacultyAnalyticsPage } from "./pages/faculty/FacultyAnalyticsPage";

import { AdminDashboardPage } from "./pages/admin/AdminDashboardPage";
import { AdminUsersPage } from "./pages/admin/AdminUsersPage";
import { AdminCatalogPage } from "./pages/admin/AdminCatalogPage";
import { AdminTimetablePage } from "./pages/admin/AdminTimetablePage";
import { AdminApprovalsPage } from "./pages/admin/AdminApprovalsPage";
import { AdminSettingsPage } from "./pages/admin/AdminSettingsPage";
import { AdminAuditLogPage } from "./pages/admin/AdminAuditLogPage";
import { AdminImportsPage } from "./pages/admin/AdminImportsPage";
import { AdminExportsPage } from "./pages/admin/AdminExportsPage";

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false
    }
  }
});

function RootRedirect() {
  const { user, initializing } = useAuth();
  if (initializing) return null;
  return <Navigate to={homeRouteFor(user)} replace />;
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <AuthProvider>
          <BrowserRouter>
            <Routes>
              <Route path="/" element={<RootRedirect />} />

              <Route element={<GuestOnly />}>
                <Route path="/login" element={<LoginPage />} />
                <Route path="/signup" element={<SignupPage />} />
              </Route>

              <Route element={<RequireAuth allowPendingProfile />}>
                <Route path="/profile-setup" element={<ProfileSetupPage />} />
              </Route>

              <Route element={<RequireRole roles={["STUDENT"]} />}>
                <Route element={<AppLayout />}>
                  <Route path="/student" element={<StudentDashboardPage />} />
                  <Route path="/student/mark" element={<MarkAttendancePage />} />
                  <Route path="/student/subjects/:offeringId" element={<SubjectDetailPage />} />
                  <Route path="/student/alerts" element={<StudentAlertsPage />} />
                </Route>
              </Route>

              <Route element={<RequireRole roles={["FACULTY"]} />}>
                <Route element={<AppLayout />}>
                  <Route path="/faculty" element={<FacultyDashboardPage />} />
                  <Route path="/faculty/mappings" element={<FacultyMappingsPage />} />
                  <Route path="/faculty/sessions/:id" element={<SessionControlPage />} />
                  <Route path="/faculty/analytics" element={<FacultyAnalyticsPage />} />
                </Route>
              </Route>

              <Route element={<RequireRole roles={["ADMIN"]} />}>
                <Route element={<AppLayout />}>
                  <Route path="/admin" element={<AdminDashboardPage />} />
                  <Route path="/admin/users" element={<AdminUsersPage />} />
                  <Route path="/admin/catalog" element={<AdminCatalogPage />} />
                  <Route path="/admin/timetable" element={<AdminTimetablePage />} />
                  <Route path="/admin/approvals" element={<AdminApprovalsPage />} />
                  <Route path="/admin/settings" element={<AdminSettingsPage />} />
                  <Route path="/admin/audit" element={<AdminAuditLogPage />} />
                  <Route path="/admin/imports" element={<AdminImportsPage />} />
                  <Route path="/admin/exports" element={<AdminExportsPage />} />
                </Route>
              </Route>

              <Route path="*" element={<RootRedirect />} />
            </Routes>
          </BrowserRouter>
        </AuthProvider>
      </ToastProvider>
    </QueryClientProvider>
  );
}
