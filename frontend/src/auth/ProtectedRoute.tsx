import type { ReactNode } from "react";
import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "./AuthContext";
import { PageState } from "../components/PageState";
import type { Role } from "../types/api";

export function ProtectedRoute({ children, roles }: { children: ReactNode; roles: Role[] }) {
  const { session, loading } = useAuth();
  const location = useLocation();

  if (loading) return <PageState kind="loading" />;
  if (!session) return <Navigate to="/login" replace state={{ from: location }} />;
  if (!roles.includes(session.user.role)) return <Navigate to="/" replace />;
  return children;
}
