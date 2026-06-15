import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "@/shared/auth/AuthContext";
import type { UserRole } from "@/shared/auth/session";

interface Props {
  role: UserRole;
  children: React.ReactNode;
}

export function ProtectedRoute({ role, children }: Props) {
  const { session } = useAuth(role);
  const location = useLocation();
  const loginPath = role === "RIDER" ? "/rider/login" : "/driver/login";

  if (!session || session.role !== role) {
    return <Navigate to={loginPath} replace state={{ from: location.pathname }} />;
  }

  return children;
}
