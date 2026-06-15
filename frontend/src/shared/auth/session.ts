export type UserRole = "RIDER" | "DRIVER";

export interface AuthSession {
  accessToken: string;
  userId: string;
  email: string;
  name: string;
  role: UserRole;
}

const LEGACY_STORAGE_KEY = "quickride:auth";

function storageKey(role: UserRole): string {
  return role === "RIDER" ? "quickride:auth:rider" : "quickride:auth:driver";
}

function migrateLegacySession(): void {
  try {
    const raw = localStorage.getItem(LEGACY_STORAGE_KEY);
    if (!raw) return;
    const session = JSON.parse(raw) as AuthSession;
    if (session.role === "RIDER" || session.role === "DRIVER") {
      localStorage.setItem(storageKey(session.role), raw);
    }
    localStorage.removeItem(LEGACY_STORAGE_KEY);
  } catch {
    localStorage.removeItem(LEGACY_STORAGE_KEY);
  }
}

migrateLegacySession();

export function inferRoleFromPath(path = window.location.pathname): UserRole {
  return path.startsWith("/driver") ? "DRIVER" : "RIDER";
}

export function loadSession(role: UserRole): AuthSession | null {
  try {
    const raw = localStorage.getItem(storageKey(role));
    if (!raw) return null;
    const session = JSON.parse(raw) as AuthSession;
    return session.role === role ? session : null;
  } catch {
    return null;
  }
}

export function saveSession(session: AuthSession): void {
  localStorage.setItem(storageKey(session.role), JSON.stringify(session));
}

export function clearSession(role?: UserRole): void {
  if (role) {
    localStorage.removeItem(storageKey(role));
    return;
  }
  localStorage.removeItem(storageKey("RIDER"));
  localStorage.removeItem(storageKey("DRIVER"));
  localStorage.removeItem(LEGACY_STORAGE_KEY);
}

export function getAccessToken(role: UserRole = inferRoleFromPath()): string | null {
  return loadSession(role)?.accessToken ?? null;
}
