import { NavLink } from "react-router-dom";
import { useTranslation } from "react-i18next";

export function AdminNavigation() {
  const { t } = useTranslation("admin");
  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `rounded-md px-3 py-2 text-sm font-medium focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 ${
      isActive ? "bg-indigo-100 text-indigo-900" : "text-slate-700 hover:bg-slate-100"
    }`;

  return (
    <nav aria-label={t("nav.label")} className="mb-6 flex flex-wrap gap-2">
      <NavLink className={linkClass} to="/admin/users">{t("nav.users")}</NavLink>
      <NavLink className={linkClass} to="/admin/books">{t("nav.books")}</NavLink>
      <NavLink className={linkClass} to="/admin/languages">{t("nav.languages")}</NavLink>
      <NavLink className={linkClass} to="/admin/audit">{t("nav.audit")}</NavLink>
    </nav>
  );
}
