import { useQuery } from "@tanstack/react-query";
import { Link, useParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getStudentProgress, getTeacherClass } from "../../api/teacherApi";
import { PageState } from "../../components/PageState";
import { TeacherNavigation } from "./TeacherNavigation";

export default function TeacherStudentProgress() {
  const { classId = "", studentId = "" } = useParams();
  const { t, i18n } = useTranslation("teacher");
  const classQuery = useQuery({
    queryKey: ["teacher-class", classId],
    queryFn: () => getTeacherClass(classId),
    enabled: Boolean(classId),
  });
  const progressQuery = useQuery({
    queryKey: ["teacher-student-progress", classId, studentId],
    queryFn: () => getStudentProgress(classId, studentId),
    enabled: Boolean(classId && studentId),
  });

  if (classQuery.isPending || progressQuery.isPending) return <PageState kind="loading" />;
  if (classQuery.isError || progressQuery.isError) {
    return <PageState kind="error" onRetry={() => {
      void classQuery.refetch();
      void progressQuery.refetch();
    }} />;
  }

  const student = progressQuery.data;
  const formatDate = (date: string | null) => date
    ? new Intl.DateTimeFormat(i18n.language, { dateStyle: "long" }).format(new Date(`${date}T00:00:00`))
    : t("studentProgress.noActivity");

  return (
    <section>
      <TeacherNavigation />
      <Link
        className="mb-4 inline-block rounded-sm text-sm font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
        to={`/teacher/classes/${classId}`}
      >
        <span>{t("studentProgress.back")}</span>
        <span className="ms-2">{classQuery.data.classroom.name}</span>
      </Link>
      <header className="mb-6">
        <h1 className="text-3xl font-bold">{student.displayName}</h1>
        <p className="mt-1 text-slate-600">{student.email}</p>
        <p className="mt-2 text-sm text-slate-600">
          <span>{t("studentProgress.lastActivity")}</span>
          <span className="ms-2">{formatDate(student.lastActivityDate)}</span>
        </p>
      </header>

      <section className="mb-8">
        <h2 className="mb-4 text-xl font-semibold">{t("studentProgress.historyTitle")}</h2>
        {student.readingHistory.length === 0 ? (
          <p className="rounded-xl border border-slate-200 bg-white p-6 text-slate-600">
            {t("studentProgress.noHistory")}
          </p>
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="w-full min-w-[700px] text-start text-sm">
              <thead className="bg-slate-100 text-slate-700">
                <tr>
                  <th className="px-4 py-3 text-start" scope="col">{t("studentProgress.book")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("studentProgress.readingLevel")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("studentProgress.status")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("studentProgress.lastPage")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("studentProgress.pageCount")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("studentProgress.secondsSpent")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {student.readingHistory.map((book) => (
                  <tr key={book.bookId}>
                    <td className="px-4 py-3 font-medium">{book.title}</td>
                    <td className="px-4 py-3">{book.readingLevel ?? t("studentProgress.notAvailable")}</td>
                    <td className="px-4 py-3">{t(`status.${book.status}`)}</td>
                    <td className="px-4 py-3">{book.lastPage}</td>
                    <td className="px-4 py-3">{book.pageCount}</td>
                    <td className="px-4 py-3">{Math.round(book.secondsSpent / 60)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5">
        <h2 className="text-xl font-semibold">{t("studentProgress.quizTitle")}</h2>
        {student.quizScores.length === 0 ? (
          <p className="mt-3 text-slate-600">{t("studentProgress.quizPlaceholder")}</p>
        ) : (
          <ul className="mt-3 divide-y divide-slate-200">
            {student.quizScores.map((attempt) => (
              <li className="flex flex-wrap justify-between gap-2 py-3" key={attempt.attemptId}>
                <span>{attempt.bookTitle}</span>
                <span className="font-semibold">{t("studentProgress.scorePercent", { score: attempt.score })}</span>
                <span className="text-sm text-slate-600">
                  {attempt.completedAt
                    ? new Intl.DateTimeFormat(i18n.language, { dateStyle: "medium" }).format(new Date(attempt.completedAt))
                    : t("studentProgress.notAvailable")}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>
    </section>
  );
}
