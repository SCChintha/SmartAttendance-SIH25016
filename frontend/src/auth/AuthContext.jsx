import { createContext, useCallback, useContext, useEffect, useState } from "react";
import {
  clearAuthTokens,
  getStoredRefreshToken,
  registerAuthCallbacks,
  setAuthTokens
} from "../api/client";
import { authApi } from "../api/endpoints";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [initializing, setInitializing] = useState(true);

  const handleLost = useCallback(() => {
    clearAuthTokens();
    setUser(null);
  }, []);

  useEffect(() => {
    registerAuthCallbacks({
      onLost: handleLost,
      onRefreshed: (u) => {
        if (u) setUser(u);
      }
    });

    const rt = getStoredRefreshToken();
    if (!rt) {
      setInitializing(false);
      return;
    }

    authApi
      .refresh(rt)
      .then((data) => {
        setAuthTokens(data.accessToken, data.refreshToken);
        setUser(data.user);
      })
      .catch(() => {
        clearAuthTokens();
        setUser(null);
      })
      .finally(() => setInitializing(false));
  }, [handleLost]);

  const applyAuth = useCallback((authResponse) => {
    setAuthTokens(authResponse.accessToken, authResponse.refreshToken);
    setUser(authResponse.user);
    return authResponse.user;
  }, []);

  const login = useCallback(
    async (credentials) => {
      const res = await authApi.login(credentials);
      return applyAuth(res);
    },
    [applyAuth]
  );

  const signup = useCallback(
    async (payload) => {
      const res = await authApi.signup(payload);
      return applyAuth(res);
    },
    [applyAuth]
  );

  const refreshMe = useCallback(async () => {
    const me = await authApi.me();
    setUser(me);
    return me;
  }, []);

  const logout = useCallback(async () => {
    const rt = getStoredRefreshToken();
    try {
      await authApi.logout(rt);
    } catch {
      // Clear local session regardless
    } finally {
      clearAuthTokens();
      setUser(null);
    }
  }, []);

  return (
    <AuthContext.Provider value={{ user, initializing, login, signup, logout, refreshMe }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside AuthProvider");
  return ctx;
}
