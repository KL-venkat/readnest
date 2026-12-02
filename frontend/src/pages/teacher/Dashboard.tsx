import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { getTeacherDashboard } from "../../api/teacherApi";
import { PageState } from "../../components/PageState";
import { TeacherNavigation } from "./TeacherNavigation";

const CHART_COLORS = ["#4338ca", "#0f766e", "#c2410c", "#7e22ce", "#0369a1", "#be123c"];

export default function TeacherDashboard() {
  const { t, i18n } = useTranslation("teacher");
  const dashboardQuery = useQuery({
    queryKey: ["teacher-dashboard"],
    queryFn: getTeacherDashboard,
  });
  const isRtl = i18n.language.split("-")[0] === "ar";

  if (dashboardQuery.isPending) return <PageState kind="loading" />;
  if (dashboardQuery.isError) {
    return <PageState kind="error" onRetry={() => void dashboardQuery.refetch()} />;
  }

  const dashboard = dashboardQuery.data;
  const activeClasses = dashboard.classes.filter((classroom) => classroom.archivedAt === null);
  const completionChart = dashboard.completionByAssignment.map((item) => ({
    ...item,
    assignmentName: `${item.className}: ${item.bookTitle}`,
  }));
  const timeChart = dashboard.readingTimeTrend.map((item) => ({
    ...item,
    displayDate: new Intl.DateTimeFormat(i18n.language, { month: "short", day: "numeric" })
      .format(new Date(`${item.date}T00:00:00`)),
    minutesRead: Math.round(item.seconds / 60),
  }));

  return (
    <section>
      <TeacherNavigation />
      <header className="mb-6">
        <h1 className="text-3xl font-bold">{t("dashboard.title")}</h1>
        <p className="mt-2 text-slate-600">{t("dashboard.subtitle")}</p>
      </header>
      <div className="mb-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {[
          { label: t("dashboard.classes"), value: dashboard.classCount },
          { label: t("dashboard.students"), value: dashboard.studentCount },
          { label: t("dashboard.activeReaders"), value: dashboard.activeReadersThisWeek },
          { label: t("dashboard.overdueAssignments"), value: dashboard.overdueAssignments },
        ].map((card) => (
          <article className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm" key={card.label}>
            <h2 className="text-sm font-medium text-slate-600">{card.label}</h2>
            <p className="mt-2 text-3xl font-bold text-indigo-900">{card.value}</p>
          </article>
        ))}
      </div>

      {dashboard.classCount === 0 && (
        <div className="mb-6 rounded-xl border border-slate-200 bg-white p-6 text-slate-700">
          <p>{t("dashboard.emptyClasses")}</p>
          <Link className="mt-2 inline-block font-semibold text-indigo-700 underline" to="/teacher/classes">
            {t("nav.classes")}
          </Link>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <figure className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-lg font-semibold">{t("dashboard.completionTitle")}</h2>
          <figcaption className="mt-1 text-sm text-slate-600">
            {t("dashboard.completionAlt", { count: completionChart.length })}
          </figcaption>
          {completionChart.length === 0 ? (
            <p className="py-12 text-center text-slate-600">{t("classes.empty")}</p>
          ) : (
            <>
              <div aria-hidden="true" className="mt-4 h-72" dir={isRtl ? "rtl" : "ltr"}>
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart
                    data={completionChart}
                    layout="vertical"
                    margin={isRtl ? { left: 8, right: 12, top: 8, bottom: 8 } : { left: 12, right: 8, top: 8, bottom: 8 }}
                  >
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis domain={[0, 100]} tick={{ fontSize: 12 }} tickLine={false} type="number" />
                    <YAxis
                      dataKey="assignmentName"
                      interval={0}
                      orientation={isRtl ? "right" : "left"}
                      tick={{ fontSize: 11 }}
                      type="category"
                      width={145}
                    />
                    <Tooltip formatter={(value) => [`${value}%`, t("dashboard.percentage")]} />
                    <Bar dataKey="completionRate" fill={CHART_COLORS[0]} name={t("dashboard.percentage")} radius={[0, 4, 4, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
              <table className="sr-only">
                <caption>{t("dashboard.dataTable")}</caption>
                <thead><tr><th>{t("dashboard.assignmentName")}</th><th>{t("dashboard.percentage")}</th></tr></thead>
                <tbody>
                  {completionChart.map((row) => (
                    <tr key={row.assignmentId}>
                      <td>{row.assignmentName}</td>
                      <td>{row.completionRate}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </>
          )}
        </figure>

        <figure className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-lg font-semibold">{t("dashboard.readingTimeTitle")}</h2>
          <figcaption className="mt-1 text-sm text-slate-600">{t("dashboard.readingTimeAlt")}</figcaption>
          <div aria-hidden="true" className="mt-4 h-72" dir={isRtl ? "rtl" : "ltr"}>
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={timeChart} margin={{ left: 8, right: 8, top: 8, bottom: 8 }}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="displayDate" tick={{ fontSize: 11 }} />
                <YAxis orientation={isRtl ? "right" : "left"} tick={{ fontSize: 11 }} />
                <Tooltip formatter={(value) => [value, t("dashboard.minutes")]} />
                <Line dataKey="minutesRead" name={t("dashboard.minutes")} stroke={CHART_COLORS[1]} strokeWidth={3} type="monotone" />
              </LineChart>
            </ResponsiveContainer>
          </div>
          <table className="sr-only">
            <caption>{t("dashboard.dataTable")}</caption>
            <thead><tr><th>{t("dashboard.date")}</th><th>{t("dashboard.minutes")}</th></tr></thead>
            <tbody>
              {timeChart.map((row) => (
                <tr key={row.date}><td>{row.displayDate}</td><td>{row.minutesRead}</td></tr>
              ))}
            </tbody>
          </table>
        </figure>

        <figure className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-2">
          <h2 className="text-lg font-semibold">{t("dashboard.levelsTitle")}</h2>
          <figcaption className="mt-1 text-sm text-slate-600">{t("dashboard.levelsAlt")}</figcaption>
          {dashboard.levelDistribution.length === 0 ? (
            <p className="py-12 text-center text-slate-600">{t("dashboard.emptyClasses")}</p>
          ) : (
            <>
              <div aria-hidden="true" className="mt-4 h-72" dir={isRtl ? "rtl" : "ltr"}>
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie
                      data={dashboard.levelDistribution}
                      dataKey="studentCount"
                      nameKey="readingLevel"
                      outerRadius={100}
                      label
                    >
                      {dashboard.levelDistribution.map((item, index) => (
                        <Cell fill={CHART_COLORS[index % CHART_COLORS.length]} key={item.readingLevel} />
                      ))}
                    </Pie>
                    <Tooltip />
                    <Legend align={isRtl ? "right" : "left"} />
                  </PieChart>
                </ResponsiveContainer>
              </div>
              <table className="sr-only">
                <caption>{t("dashboard.dataTable")}</caption>
                <thead><tr><th>{t("dashboard.readingLevel")}</th><th>{t("dashboard.studentCount")}</th></tr></thead>
                <tbody>
                  {dashboard.levelDistribution.map((row) => (
                    <tr key={row.readingLevel}><td>{row.readingLevel}</td><td>{row.studentCount}</td></tr>
                  ))}
                </tbody>
              </table>
            </>
          )}
        </figure>
      </div>
      {activeClasses.length > 0 && (
        <section className="mt-8">
          <h2 className="mb-3 text-xl font-semibold">{t("nav.classes")}</h2>
          <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {activeClasses.map((classroom) => (
              <li className="rounded-xl border border-slate-200 bg-white p-4" key={classroom.id}>
                <Link
                  className="font-semibold text-indigo-800 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                  to={`/teacher/classes/${classroom.id}`}
                >
                  {classroom.name}
                </Link>
                <p className="mt-1 text-sm text-slate-600">
                  {t("classes.students", { count: classroom.studentCount })}
                </p>
              </li>
            ))}
          </ul>
        </section>
      )}
    </section>
  );
}
