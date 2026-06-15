import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import {
  clearSession,
  loadSession,
  saveSession,
  type AuthSession,
  type UserRole,
} from "@/shared/auth/session";
import * as api from "@/shared/api/client";

interface AuthContextValue {
  getSession: (role: UserRole) => AuthSession | null;
  login: (role: UserRole, email: string, password: string) => Promise<void>;
  logout: (role: UserRole) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessions, setSessions] = useState<Record<UserRole, AuthSession | null>>(() => ({
    RIDER: loadSession("RIDER"),
    DRIVER: loadSession("DRIVER"),
  }));

  const login = useCallback(async (role: UserRole, email: string, password: string) => {
    const response =
      role === "RIDER"
        ? await api.loginRider(email, password)
        : await api.loginDriver(email, password);

    const next: AuthSession = {
      accessToken: response.accessToken,
      userId: response.userId,
      email: response.email,
      name: response.name,
      role: response.role as UserRole,
    };
    saveSession(next);
    setSessions((prev) => ({ ...prev, [role]: next }));
  }, []);

  const logout = useCallback((role: UserRole) => {
    clearSession(role);
    setSessions((prev) => ({ ...prev, [role]: null }));
  }, []);

  const getSession = useCallback((role: UserRole) => sessions[role], [sessions]);

  const value = useMemo(
    () => ({ getSession, login, logout }),
    [getSession, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(role: UserRole) {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used within AuthProvider");
  }

  return {
    session: ctx.getSession(role),
    login: (email: string, password: string) => ctx.login(role, email, password),
    logout: () => ctx.logout(role),
  };
}
