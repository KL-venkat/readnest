import { useEffect, useState, type ReactNode } from "react";
import { Link, NavLink } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { LanguageSwitcher } from "./LanguageSwitcher";
import { useAuth } from "../auth/AuthContext";
import { subscribeToApiWake, type ApiWakeState } from "../api/client";
import type { Role } from "../types/api";

interface NavigationItem {
  href: string;
  label: string;
  roles?: Role[];
}

export function AppLayout({ children }: { children: ReactNode }) {
  const { t } = useTranslation("common");
  const { session, logout, authError, clearAuthError } = useAuth();
  const [logoutError, setLogoutError] = useState(false);
  const [apiWakeState, setApiWakeState] = useState<ApiWakeState>(null);
  const role = session?.user.role;
  const navigation: NavigationItem[] = [
    { href: "/student", label: t("nav.home"), roles: ["STUDENT"] },
    { href: "/library", label: t("nav.library"), roles: ["STUDENT", "TEACHER", "ADMIN"] },
    { href: "/assignments", label: t("nav.assignments"), roles: ["STUDENT"] },
    { href: "/badges", label: t("nav.badges"), roles: ["STUDENT"] },
    { href: "/teacher", label: t("nav.teacher"), roles: ["TEACHER", "ADMIN"] },
    { href: "/quiz", label: t("nav.quizzes"), roles: ["STUDENT"] },
    { href: "/admin/users", label: t("nav.admin"), roles: ["ADMIN"] },
  ];

  useEffect(() => subscribeToApiWake(setApiWakeState), []);

  async function handleLogout() {
    setLogoutError(false);
    try {
      await logout();
    } catch {
      setLogoutError(true);
    }
  }

  return (
    <div className="flex min-h-screen flex-col bg-slate-50 text-slate-900">
      <a className="sr-only z-50 rounded bg-white p-3 text-indigo-800 focus:not-sr-only focus:fixed focus:start-4 focus:top-4 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" href="#main-content">
        {t("skipToContent")}
      </a>
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-4 py-4 sm:px-6 lg:px-8">
          <Link className="text-xl font-bold text-indigo-700" to="/">{t("brand")}</Link>
          <nav aria-label={t("navigation")} className="flex flex-wrap items-center gap-x-5 gap-y-2">
            {navigation.filter((item) => session && item.roles?.includes(role!)).map((item) => (
              <NavLink
                key={item.href}
                className={({ isActive }) => `text-sm font-medium ${isActive ? "text-indigo-700" : "text-slate-700 hover:text-indigo-700"}`}
                to={item.href}
              >
                {item.label}
              </NavLink>
            ))}
            {!session && <NavLink className="text-sm font-medium text-slate-700 hover:text-indigo-700" to="/login">{t("nav.login")}</NavLink>}
            {!session && <NavLink className="text-sm font-medium text-slate-700 hover:text-indigo-700" to="/register">{t("nav.register")}</NavLink>}
            {session && <span className="text-sm text-slate-600">{session.user.displayName}</span>}
            {session && <button className="text-sm font-medium text-slate-700 hover:text-indigo-700" onClick={() => void handleLogout()}>{t("nav.logout")}</button>}
            <LanguageSwitcher />
          </nav>
        </div>
      </header>
      {apiWakeState && (
        <section
          aria-live="polite"
          className="mx-auto mt-4 flex w-full max-w-7xl flex-wrap items-center justify-between gap-3 rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-950 sm:px-6 lg:px-8"
          role={apiWakeState === "unavailable" ? "alert" : "status"}
        >
          <div>
            <h2 className="font-semibold">{t("serverWake.title")}</h2>
            <p>{t(apiWakeState === "waking" ? "serverWake.message" : "serverWake.unavailable")}</p>
          </div>
          {apiWakeState === "unavailable" && (
            <button
              className="rounded border border-amber-800 px-3 py-2 font-semibold focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-amber-900"
              onClick={() => window.location.reload()}
              type="button"
            >
              {t("retry")}
            </button>
          )}
        </section>
      )}
      {(authError || logoutError) && (
        <div className="mx-auto mt-4 flex w-full max-w-7xl items-center justify-between gap-4 px-4 text-sm text-red-700 sm:px-6 lg:px-8" role="alert">
          <span>{authError ? t(authError) : t("errors.logout")}</span>
          <button className="underline" onClick={() => { clearAuthError(); setLogoutError(false); }}>{t("dismiss")}</button>
        </div>
      )}
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8 sm:px-6 lg:px-8" id="main-content" tabIndex={-1}>{children}</main>
      <footer className="border-t border-slate-200 bg-white">
        <div className="mx-auto max-w-7xl px-4 py-5 text-start text-sm text-slate-600 sm:px-6 lg:px-8">
          {t("footer")}
        </div>
      </footer>
    </div>
  );
}
