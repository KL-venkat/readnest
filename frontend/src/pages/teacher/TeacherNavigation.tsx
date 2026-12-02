import { NavLink, useParams } from "react-router-dom";
import { useTranslation } from "react-i18next";

export function TeacherNavigation() {
  const { t } = useTranslation("teacher");
  const { classId } = useParams<{ classId: string }>();
  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `rounded-md px-3 py-2 text-sm font-medium focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 ${
      isActive ? "bg-indigo-100 text-indigo-900" : "text-slate-700 hover:bg-slate-100"
    }`;

  return (
    <nav aria-label={t("nav.navigationLabel")} className="mb-6 flex flex-wrap gap-2">
      <NavLink className={linkClass} end to="/teacher">{t("nav.dashboard")}</NavLink>
      <NavLink className={linkClass} to="/teacher/classes">{t("nav.classes")}</NavLink>
      {classId && <NavLink className={linkClass} to={`/teacher/classes/${classId}/quizzes`}>{t("nav.quizzes")}</NavLink>}
      {classId && <NavLink className={linkClass} to={`/teacher/classes/${classId}/leaderboard`}>{t("nav.leaderboard")}</NavLink>}
    </nav>
  );
}
