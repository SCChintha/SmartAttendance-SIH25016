import { apiClient } from "./client";

export const authApi = {
  signup: (payload) => apiClient.post("/auth/signup", payload).then((r) => r.data),
  login: (payload) => apiClient.post("/auth/login", payload).then((r) => r.data),
  refresh: (refreshToken) => apiClient.post("/auth/refresh", { refreshToken }).then((r) => r.data),
  logout: (refreshToken) => apiClient.post("/auth/logout", { refreshToken }).then((r) => r.data),
  me: () => apiClient.get("/auth/me").then((r) => r.data)
};

export const profileApi = {
  getMe: () => apiClient.get("/profile/me").then((r) => r.data),
  saveStudent: (payload) => apiClient.put("/profile/student", payload).then((r) => r.data),
  saveFaculty: (payload) => apiClient.put("/profile/faculty", payload).then((r) => r.data)
};

export const catalogApi = {
  listDepartments: (params = { page: 0, size: 100 }) =>
    apiClient.get("/departments", { params }).then((r) => r.data),
  createDepartment: (payload) => apiClient.post("/departments", payload).then((r) => r.data),
  deleteDepartment: (id) => apiClient.delete(`/departments/${id}`),

  listTerms: (params = { page: 0, size: 100 }) =>
    apiClient.get("/terms", { params }).then((r) => r.data),
  createTerm: (payload) => apiClient.post("/terms", payload).then((r) => r.data),
  updateTerm: (id, payload) => apiClient.put(`/terms/${id}`, payload).then((r) => r.data),
  deleteTerm: (id) => apiClient.delete(`/terms/${id}`),

  listSections: (params = { page: 0, size: 100 }) =>
    apiClient.get("/sections", { params }).then((r) => r.data),
  createSection: (payload) => apiClient.post("/sections", payload).then((r) => r.data),
  deleteSection: (id) => apiClient.delete(`/sections/${id}`),

  listSubjects: (params = { page: 0, size: 100 }) =>
    apiClient.get("/subjects", { params }).then((r) => r.data),
  createSubject: (payload) => apiClient.post("/subjects", payload).then((r) => r.data),
  deleteSubject: (id) => apiClient.delete(`/subjects/${id}`),

  listRooms: (params = { page: 0, size: 100 }) =>
    apiClient.get("/rooms", { params }).then((r) => r.data),
  createRoom: (payload) => apiClient.post("/rooms", payload).then((r) => r.data),
  deleteRoom: (id) => apiClient.delete(`/rooms/${id}`),

  listOfferings: (params = { page: 0, size: 100 }) =>
    apiClient.get("/offerings", { params }).then((r) => r.data),
  createOffering: (payload) => apiClient.post("/offerings", payload).then((r) => r.data),
  deleteOffering: (id) => apiClient.delete(`/offerings/${id}`)
};

export const studentApi = {
  availableOfferings: () => apiClient.get("/student/offerings/available").then((r) => r.data),
  enroll: (offeringId) => apiClient.post("/student/enrollments", { offeringId }).then((r) => r.data),
  dropEnrollment: (offeringId) => apiClient.delete(`/student/enrollments/${offeringId}`),
  today: () => apiClient.get("/student/today").then((r) => r.data),
  summary: () => apiClient.get("/student/attendance/summary").then((r) => r.data),
  analytics: () => apiClient.get("/student/analytics").then((r) => r.data),
  history: (offeringId) => apiClient.get(`/student/attendance/offerings/${offeringId}/history`).then((r) => r.data),
  alerts: () => apiClient.get("/student/alerts").then((r) => r.data),
  acknowledgeAlert: (id) => apiClient.post(`/student/alerts/${id}/acknowledge`),
  markAttendance: (payload) => apiClient.post("/student/attendance/mark", payload).then((r) => r.data)
};

export const facultyApi = {
  mappings: () => apiClient.get("/faculty/mappings").then((r) => r.data),
  requestMapping: (offeringId) => apiClient.post("/faculty/mappings", { offeringId }).then((r) => r.data),
  today: () => apiClient.get("/faculty/today").then((r) => r.data),
  openSession: (id) => apiClient.post(`/faculty/sessions/${id}/open`).then((r) => r.data),
  closeSession: (id) => apiClient.post(`/faculty/sessions/${id}/close`).then((r) => r.data),
  cancelSession: (id) => apiClient.post(`/faculty/sessions/${id}/cancel`).then((r) => r.data),
  getQr: (id) => apiClient.get(`/faculty/sessions/${id}/qr`).then((r) => r.data),
  sessionRecords: (id) => apiClient.get(`/faculty/sessions/${id}/records`).then((r) => r.data),
  overrideRecord: (sessionId, studentId, payload) =>
    apiClient.put(`/faculty/sessions/${sessionId}/records/${studentId}`, payload).then((r) => r.data),
  overview: () => apiClient.get("/faculty/analytics/overview").then((r) => r.data),
  offeringAnalytics: (id) => apiClient.get(`/faculty/offerings/${id}/analytics`).then((r) => r.data)
};

export const adminApi = {
  analyticsOverview: () => apiClient.get("/admin/analytics/overview").then((r) => r.data),
  listUsers: (params) => apiClient.get("/admin/users", { params }).then((r) => r.data),
  updateUserStatus: (id, status) => apiClient.put(`/admin/users/${id}/status`, { status }).then((r) => r.data),
  createAdmin: (payload) => apiClient.post("/admin/users/admins", payload).then((r) => r.data),
  resetDevice: (studentId) => apiClient.post(`/admin/devices/${studentId}/reset`),

  listMappings: (params) => apiClient.get("/admin/mappings", { params }).then((r) => r.data),
  decideMapping: (id, decision) => apiClient.put(`/admin/mappings/${id}/decision`, { decision }).then((r) => r.data),

  listSlots: (params = { page: 0, size: 100 }) =>
    apiClient.get("/admin/timetable-slots", { params }).then((r) => r.data),
  createSlot: (payload) => apiClient.post("/admin/timetable-slots", payload).then((r) => r.data),
  updateSlot: (id, payload) => apiClient.put(`/admin/timetable-slots/${id}`, payload).then((r) => r.data),
  deleteSlot: (id) => apiClient.delete(`/admin/timetable-slots/${id}`),

  getSettings: () => apiClient.get("/admin/settings").then((r) => r.data),
  updateSettings: (payload) => apiClient.put("/admin/settings", payload).then((r) => r.data),

  listAudit: (params) => apiClient.get("/admin/audit", { params }).then((r) => r.data),
  verifyAudit: () => apiClient.get("/admin/audit/verify").then((r) => r.data),

  importStudents: (file) => {
    const form = new FormData();
    form.append("file", file);
    return apiClient
      .post("/admin/import/students", form, { headers: { "Content-Type": "multipart/form-data" } })
      .then((r) => r.data);
  },
  importTimetable: (file) => {
    const form = new FormData();
    form.append("file", file);
    return apiClient
      .post("/admin/import/timetable", form, { headers: { "Content-Type": "multipart/form-data" } })
      .then((r) => r.data);
  }
};

export const exportApi = {
  attendance: (offeringId, format = "csv", from, to) =>
    apiClient
      .get("/export/attendance", {
        params: { offeringId, format, ...(from ? { from } : {}), ...(to ? { to } : {}) },
        responseType: "blob"
      })
      .then((r) => r.data),
  student: (id, format = "csv") =>
    apiClient.get(`/export/student/${id}`, { params: { format }, responseType: "blob" }).then((r) => r.data),
  shortage: (threshold, format = "csv") =>
    apiClient
      .get("/export/shortage", {
        params: { ...(threshold ? { threshold } : {}), format },
        responseType: "blob"
      })
      .then((r) => r.data)
};
