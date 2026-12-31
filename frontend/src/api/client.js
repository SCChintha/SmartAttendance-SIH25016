import axios from "axios";

const REFRESH_KEY = "smartattend_refresh_token";
const API_BASE = (import.meta.env.VITE_API_BASE_URL || "/api").trim().replace(/\/+$/, "");

let inMemoryAccessToken = null;
let onSessionLost = null;
let onTokenRefreshed = null;
let refreshPromise = null;

export function getAccessToken() {
  return inMemoryAccessToken;
}

export function getStoredRefreshToken() {
  return localStorage.getItem(REFRESH_KEY);
}

export function setAuthTokens(accessToken, refreshToken) {
  inMemoryAccessToken = accessToken || null;
  if (refreshToken) {
    localStorage.setItem(REFRESH_KEY, refreshToken);
  }
}

export function clearAuthTokens() {
  inMemoryAccessToken = null;
  localStorage.removeItem(REFRESH_KEY);
}

export function registerAuthCallbacks({ onLost, onRefreshed }) {
  onSessionLost = onLost;
  onTokenRefreshed = onRefreshed;
}

export const apiClient = axios.create({
  baseURL: API_BASE,
  headers: {
    "Content-Type": "application/json"
  }
});

apiClient.interceptors.request.use((config) => {
  if (inMemoryAccessToken) {
    config.headers.Authorization = `Bearer ${inMemoryAccessToken}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config;
    const status = error.response?.status;
    const url = original?.url || "";

    const isAuthRoute =
      url.includes("/auth/login") ||
      url.includes("/auth/signup") ||
      url.includes("/auth/refresh");

    if (status === 401 && original && !original._retry && !isAuthRoute) {
      original._retry = true;
      const refreshToken = getStoredRefreshToken();
      if (!refreshToken) {
        clearAuthTokens();
        if (onSessionLost) onSessionLost();
        return Promise.reject(error);
      }

      try {
        if (!refreshPromise) {
          refreshPromise = axios
            .post(`${API_BASE}/auth/refresh`, { refreshToken })
            .then((res) => res.data)
            .finally(() => {
              refreshPromise = null;
            });
        }
        const authData = await refreshPromise;
        setAuthTokens(authData.accessToken, authData.refreshToken);
        if (onTokenRefreshed) onTokenRefreshed(authData.user);
        original.headers.Authorization = `Bearer ${authData.accessToken}`;
        return apiClient(original);
      } catch (refreshErr) {
        clearAuthTokens();
        if (onSessionLost) onSessionLost();
        return Promise.reject(refreshErr);
      }
    }

    return Promise.reject(error);
  }
);
