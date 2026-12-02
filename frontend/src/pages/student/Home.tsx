import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getStudentHome } from "../../api/studentApi";
import { useAuth } from "../../auth/AuthContext";
import { PageState } from "../../components/PageState";

export default function Home() {
  const { t, i18n } = useTranslation("student");
  const { session } = useAuth();
  const homeQuery = useQuery({ queryKey: ["student-home"], queryFn: getStudentHome });

  if (homeQuery.isPending) return <PageState kind="loading" />;
  if (homeQuery.isError) return <PageState kind="error" onRetry={() => void homeQuery.refetch()} />;

  const home = homeQuery.data;
  const formatDueDate = (date: string | null) => date
    ? new Intl.DateTimeFormat(i18n.language, { dateStyle: "medium" }).format(new Date(`${date}T00:00:00`))
    : t("noDueDate");

  return (
    <div className="space-y-10">
      <header>
        <h1 className="text-3xl font-bold">{t("greeting", { name: session?.user.displayName ?? "" })}</h1>
        <p className="mt-2 text-slate-600">{t("readingLevel", { level: home.readingLevel })}</p>
        <div className="mt-4 inline-flex items-center gap-2 rounded-full bg-amber-100 px-4 py-2 text-sm font-semibold text-amber-950">
          <span>{t("streakSummary", { streak: t("streak"), days: t("days", { count: home.streak.currentDays }) })}</span>
        </div>
      </header>

      <section aria-labelledby="continue-reading-heading">
        <h2 className="mb-4 text-2xl font-semibold" id="continue-reading-heading">{t("continueReading")}</h2>
        {home.continueReading.length === 0 ? (
          <p className="rounded-xl border border-slate-200 bg-white p-6 text-slate-600">{t("continueEmpty")}</p>
        ) : (
          <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {home.continueReading.map(({ book, lastPage }) => (
              <li className="rounded-xl border border-slate-200 bg-white p-5" key={book.bookId}>
                <h3 className="text-lg font-semibold">{book.title}</h3>
                <p className="mt-2 text-sm text-slate-600">{t("pageOf", { page: Math.max(1, lastPage), count: book.pageCount })}</p>
                <Link
                  className="mt-4 inline-flex rounded-md bg-indigo-700 px-4 py-2 font-medium text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700"
                  to={`/reader/${book.bookId}?edition=${encodeURIComponent(book.editionId)}&page=${lastPage}`}
                >
                  {t("openBook")}
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section aria-labelledby="assignments-due-heading">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-2xl font-semibold" id="assignments-due-heading">{t("assignmentsDue")}</h2>
          <Link className="font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" to="/assignments">
            {t("allAssignments")}
          </Link>
        </div>
        {home.assignmentsDueSoon.length === 0 ? (
          <p className="rounded-xl border border-slate-200 bg-white p-6 text-slate-600">{t("assignmentsEmpty")}</p>
        ) : (
          <ul className="grid gap-4 sm:grid-cols-2">
            {home.assignmentsDueSoon.map((assignment) => (
              <li className="rounded-xl border border-slate-200 bg-white p-5" key={assignment.assignmentId}>
                <h3 className="font-semibold">{assignment.book.title}</h3>
                <p className="mt-2 text-sm text-slate-600">{t("dueDate", { date: formatDueDate(assignment.dueDate) })}</p>
                <Link className="mt-3 inline-flex font-medium text-indigo-700 underline" to={`/books/${assignment.book.bookId}?assignmentId=${encodeURIComponent(assignment.assignmentId)}`}>
                  {t("openBook")}
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section aria-labelledby="recommendations-heading">
        <h2 className="mb-4 text-2xl font-semibold" id="recommendations-heading">{t("recommendations")}</h2>
        {home.recommendations.length === 0 ? (
          <p className="rounded-xl border border-slate-200 bg-white p-6 text-slate-600">{t("recommendationsEmpty")}</p>
        ) : (
          <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {home.recommendations.map((book) => (
              <li className="rounded-xl border border-slate-200 bg-white p-5" key={book.editionId}>
                {book.coverUrl && <img alt={book.title} className="mb-4 h-40 w-full rounded-md object-cover" loading="lazy" src={book.coverUrl} />}
                <h3 className="text-lg font-semibold">{book.title}</h3>
                <p className="mt-2 line-clamp-3 text-sm text-slate-600">{book.description}</p>
                <Link className="mt-4 inline-flex font-medium text-indigo-700 underline" to={`/books/${book.bookId}`}>
                  {t("openBook")}
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
