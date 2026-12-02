import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FormEvent, useEffect, useMemo, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import {
  addClassStudent,
  deleteClassAssignment,
  getClassAlerts,
  getClassProgressCsv,
  getClassQuizResults,
  getTeacherClass,
  regenerateJoinCode,
  removeClassStudent,
  updateTeacherClass,
} from "../../api/teacherApi";
import { PageState } from "../../components/PageState";
import type { ClassStudent } from "../../types/api";
import { TeacherNavigation } from "./TeacherNavigation";

type StatusFilter = "ALL" | ClassStudent["status"];
type SortKey = "name" | "progress" | "activity";

const buttonClass =
  "rounded-md border border-slate-300 px-3 py-2 text-sm font-medium text-slate-800 hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50";
const fieldClass =
  "rounded-md border border-slate-300 bg-white px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700";

export default function TeacherClassDetail() {
  const { classId = "" } = useParams();
  const { t, i18n } = useTranslation("teacher");
  const queryClient = useQueryClient();
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [errorKey, setErrorKey] = useState<string | null>(null);
  const [copyError, setCopyError] = useState(false);
  const [copied, setCopied] = useState(false);
  const [statusFilter, setStatusFilter] = useState<StatusFilter>("ALL");
  const [sortKey, setSortKey] = useState<SortKey>("name");
  const [sortDirection, setSortDirection] = useState<"asc" | "desc">("asc");
  const classQuery = useQuery({
    queryKey: ["teacher-class", classId],
    queryFn: () => getTeacherClass(classId),
    enabled: Boolean(classId),
  });
  const alertsQuery = useQuery({
    queryKey: ["teacher-class-alerts", classId],
    queryFn: () => getClassAlerts(classId),
    enabled: Boolean(classId),
  });
  const quizResultsQuery = useQuery({
    queryKey: ["teacher-class-quiz-results", classId],
    queryFn: () => getClassQuizResults(classId),
    enabled: Boolean(classId),
  });

  useEffect(() => {
    if (classQuery.data) setName(classQuery.data.classroom.name);
  }, [classQuery.data?.classroom.name]);

  const invalidateClass = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["teacher-class", classId] }),
      queryClient.invalidateQueries({ queryKey: ["teacher-class-alerts", classId] }),
      queryClient.invalidateQueries({ queryKey: ["teacher-classes"] }),
      queryClient.invalidateQueries({ queryKey: ["teacher-dashboard"] }),
    ]);
  };
  const updateMutation = useMutation({
    mutationFn: () => updateTeacherClass(classId, name.trim()),
    onSuccess: invalidateClass,
    onError: () => setErrorKey("classDetail.editFailed"),
  });
  const addStudentMutation = useMutation({
    mutationFn: () => addClassStudent(classId, email.trim()),
    onSuccess: async () => {
      setEmail("");
      setErrorKey(null);
      await invalidateClass();
    },
    onError: () => setErrorKey("classDetail.studentAddFailed"),
  });
  const removeStudentMutation = useMutation({
    mutationFn: (studentId: string) => removeClassStudent(classId, studentId),
    onSuccess: invalidateClass,
    onError: () => setErrorKey("classDetail.removeFailed"),
  });
  const regenerateMutation = useMutation({
    mutationFn: () => regenerateJoinCode(classId),
    onSuccess: async () => {
      setCopyError(false);
      setCopied(false);
      setErrorKey(null);
      await invalidateClass();
    },
    onError: () => setErrorKey("classDetail.regenerateFailed"),
  });
  const deleteAssignmentMutation = useMutation({
    mutationFn: (assignmentId: string) => deleteClassAssignment(classId, assignmentId),
    onSuccess: invalidateClass,
    onError: () => setErrorKey("classDetail.deleteFailed"),
  });

  const students = useMemo(() => {
    const allStudents = classQuery.data?.students ?? [];
    return allStudents
      .filter((student) => statusFilter === "ALL" || student.status === statusFilter)
      .sort((left, right) => {
        let comparison = 0;
        if (sortKey === "name") comparison = left.displayName.localeCompare(right.displayName, i18n.language);
        if (sortKey === "progress") {
          comparison = left.totalAssignments === right.totalAssignments
            ? left.completedAssignments - right.completedAssignments
            : left.totalAssignments - right.totalAssignments;
        }
        if (sortKey === "activity") {
          comparison = (left.lastActivityDate ?? "").localeCompare(right.lastActivityDate ?? "");
        }
        return sortDirection === "asc" ? comparison : -comparison;
      });
  }, [classQuery.data?.students, i18n.language, sortDirection, sortKey, statusFilter]);

  function submitName(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorKey(null);
    updateMutation.mutate();
  }

  function submitStudent(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorKey(null);
    addStudentMutation.mutate();
  }

  async function copyJoinCode(joinCode: string) {
    try {
      await navigator.clipboard.writeText(joinCode);
      setCopied(true);
      setCopyError(false);
    } catch {
      setCopyError(true);
      setCopied(false);
    }
  }

  async function downloadCsv() {
    try {
      const csv = await getClassProgressCsv(classId);
      const url = URL.createObjectURL(csv);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = "class-progress.csv";
      anchor.click();
      URL.revokeObjectURL(url);
      setErrorKey(null);
    } catch {
      setErrorKey("classDetail.csvFailed");
    }
  }

  function changeSort(nextSort: SortKey) {
    if (sortKey === nextSort) {
      setSortDirection((current) => current === "asc" ? "desc" : "asc");
    } else {
      setSortKey(nextSort);
      setSortDirection("asc");
    }
  }

  if (classQuery.isPending) return <PageState kind="loading" />;
  if (classQuery.isError) {
    return <PageState kind="error" onRetry={() => void classQuery.refetch()} />;
  }

  const { classroom, assignments } = classQuery.data;
  const archived = classroom.archivedAt !== null;
  const formatActivity = (date: string | null) => date
    ? new Intl.DateTimeFormat(i18n.language, { dateStyle: "medium" }).format(new Date(`${date}T00:00:00`))
    : t("classDetail.unknownActivity");
  const formatDate = (date: string) =>
    new Intl.DateTimeFormat(i18n.language, { dateStyle: "medium" }).format(new Date(`${date}T00:00:00`));

  return (
    <section>
      <TeacherNavigation />
      <Link className="mb-4 inline-block rounded-sm text-sm font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" to="/teacher/classes">
        {t("classDetail.backToClasses")}
      </Link>
      <header className="mb-6 flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
        <div>
          <h1 className="text-3xl font-bold">{classroom.name}</h1>
          {archived && <p className="mt-2 text-sm text-slate-600">{t("classes.archived")}</p>}
        </div>
        <button className={buttonClass} onClick={() => void downloadCsv()} type="button">
          {t("classDetail.csvExport")}
        </button>
        <Link className={buttonClass} to={`/teacher/classes/${classId}/leaderboard`}>
          {t("quiz:leaderboard.title")}
        </Link>
      </header>

      <div className="mb-6 grid gap-5 lg:grid-cols-2">
        <form className="rounded-xl border border-slate-200 bg-white p-5" onSubmit={submitName}>
          <label className="mb-2 block text-sm font-medium" htmlFor="edit-class-name">{t("classDetail.nameLabel")}</label>
          <div className="flex flex-wrap gap-2">
            <input
              className={`${fieldClass} min-w-0 flex-1`}
              disabled={archived}
              id="edit-class-name"
              maxLength={160}
              onChange={(event) => setName(event.target.value)}
              required
              value={name}
            />
            <button className={buttonClass} disabled={archived || updateMutation.isPending || !name.trim()} type="submit">
              {t("classDetail.saveName")}
            </button>
          </div>
        </form>
        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <p className="text-sm font-medium">{t("classDetail.joinCode")}</p>
          <p className="mt-1 font-mono text-2xl font-bold tracking-widest" dir="ltr">{classroom.joinCode}</p>
          <div className="mt-3 flex flex-wrap gap-2">
            <button className={buttonClass} onClick={() => void copyJoinCode(classroom.joinCode)} type="button">
              {copied ? t("classDetail.copySuccess") : t("classDetail.copyCode")}
            </button>
            <button
              className={buttonClass}
              disabled={archived || regenerateMutation.isPending}
              onClick={() => regenerateMutation.mutate()}
              type="button"
            >
              {t("classDetail.regenerateCode")}
            </button>
          </div>
          {copyError && <p className="mt-2 text-sm text-red-700" role="alert">{t("classDetail.copyFailed")}</p>}
        </div>
      </div>

      {errorKey && <p className="mb-4 text-sm text-red-700" role="alert">{t(errorKey)}</p>}

      <form className="mb-6 rounded-xl border border-slate-200 bg-white p-5" onSubmit={submitStudent}>
        <h2 className="text-lg font-semibold">{t("classDetail.addStudent")}</h2>
        <div className="mt-3 flex flex-col gap-3 sm:flex-row">
          <div className="flex-1">
            <label className="mb-1 block text-sm font-medium" htmlFor="student-email">
              {t("classDetail.studentEmail")}
            </label>
            <input
              autoComplete="email"
              className={`${fieldClass} w-full`}
              disabled={archived}
              id="student-email"
              onChange={(event) => setEmail(event.target.value)}
              required
              type="email"
              value={email}
            />
          </div>
          <button
            className="self-end rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50"
            disabled={archived || addStudentMutation.isPending}
            type="submit"
          >
            {t("classDetail.addStudentButton")}
          </button>
        </div>
      </form>

      <section className="mb-8">
        <div className="mb-4 flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
          <h2 className="text-xl font-semibold">{t("classDetail.roster")}</h2>
          <div className="flex flex-wrap gap-2">
            <label className="sr-only" htmlFor="status-filter">{t("classDetail.filterStatus")}</label>
            <select
              className={fieldClass}
              id="status-filter"
              onChange={(event) => setStatusFilter(event.target.value as StatusFilter)}
              value={statusFilter}
            >
              <option value="ALL">{t("classDetail.allStatuses")}</option>
              <option value="NOT_STARTED">{t("status.NOT_STARTED")}</option>
              <option value="IN_PROGRESS">{t("status.IN_PROGRESS")}</option>
              <option value="COMPLETED">{t("status.COMPLETED")}</option>
            </select>
            <label className="sr-only" htmlFor="sort-students">{t("classDetail.sortByName")}</label>
            <select
              className={fieldClass}
              id="sort-students"
              onChange={(event) => setSortKey(event.target.value as SortKey)}
              value={sortKey}
            >
              <option value="name">{t("classDetail.sortByName")}</option>
              <option value="progress">{t("classDetail.sortByProgress")}</option>
              <option value="activity">{t("classDetail.sortByActivity")}</option>
            </select>
            <button
              aria-label={sortDirection === "asc" ? t("classDetail.sortAscending") : t("classDetail.sortDescending")}
              className={buttonClass}
              onClick={() => setSortDirection((current) => current === "asc" ? "desc" : "asc")}
              type="button"
            >
              {sortDirection === "asc" ? t("classDetail.sortAscending") : t("classDetail.sortDescending")}
            </button>
          </div>
        </div>
        {students.length === 0 ? (
          <p className="rounded-xl border border-slate-200 bg-white p-6 text-slate-600">
            {classQuery.data.students.length === 0 ? t("classDetail.noStudents") : t("classDetail.noStudentsMatch")}
          </p>
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="w-full min-w-[850px] text-start text-sm">
              <thead className="bg-slate-100 text-slate-700">
                <tr>
                  <th className="px-4 py-3 text-start" scope="col">
                    <button className="rounded-sm underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" onClick={() => changeSort("name")} type="button">
                      {t("classDetail.studentName")}
                    </button>
                  </th>
                  <th className="px-4 py-3 text-start" scope="col">{t("classDetail.readingLevel")}</th>
                  <th className="px-4 py-3 text-start" scope="col">
                    <button className="rounded-sm underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" onClick={() => changeSort("progress")} type="button">
                      {t("classDetail.progress")}
                    </button>
                  </th>
                  <th className="px-4 py-3 text-start" scope="col">{t("classDetail.timeSpent")}</th>
                  <th className="px-4 py-3 text-start" scope="col">
                    <button className="rounded-sm underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" onClick={() => changeSort("activity")} type="button">
                      {t("classDetail.lastActivity")}
                    </button>
                  </th>
                  <th className="px-4 py-3 text-start" scope="col">{t("classDetail.status")}</th>
                  <th className="px-4 py-3 text-start" scope="col"><span className="sr-only">{t("classDetail.viewProgress")}</span></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {students.map((student) => (
                  <tr key={student.studentId}>
                    <td className="px-4 py-3">
                      <p className="font-medium">{student.displayName}</p>
                      <p className="text-slate-600">{student.email}</p>
                    </td>
                    <td className="px-4 py-3">{student.readingLevel}</td>
                    <td className="px-4 py-3">
                      {t("classDetail.progressCount", {
                        completed: student.completedAssignments,
                        total: student.totalAssignments,
                      })}
                    </td>
                    <td className="px-4 py-3">{t("classDetail.minutes", { count: Math.round(student.secondsSpent / 60) })}</td>
                    <td className="px-4 py-3">{formatActivity(student.lastActivityDate)}</td>
                    <td className="px-4 py-3">
                      <span className="rounded-full bg-slate-100 px-2 py-1">{t(`status.${student.status}`)}</span>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap gap-2">
                        <Link
                          className="rounded-sm font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                          to={`/teacher/classes/${classId}/students/${student.studentId}`}
                        >
                          {t("classDetail.viewProgress")}
                        </Link>
                        {!archived && (
                          <button
                            aria-label={`${t("classDetail.removeStudent")}: ${student.displayName}`}
                            className="rounded-sm text-red-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-red-700"
                            onClick={() => {
                              if (window.confirm(t("classDetail.removeConfirm"))) {
                                removeStudentMutation.mutate(student.studentId);
                              }
                            }}
                            type="button"
                          >
                            {t("classDetail.removeStudent")}
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="mb-8">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-xl font-semibold">{t("classDetail.assignmentsTitle")}</h2>
          {!archived && (
            <Link className="rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700" to={`/teacher/classes/${classId}/assign`}>
              {t("classDetail.assignBook")}
            </Link>
          )}
        </div>
        {assignments.length === 0 ? (
          <p className="rounded-xl border border-slate-200 bg-white p-6 text-slate-600">{t("classDetail.noAssignments")}</p>
        ) : (
          <ul className="space-y-3">
            {assignments.map((assignment) => (
              <li className="flex flex-col justify-between gap-4 rounded-xl border border-slate-200 bg-white p-5 sm:flex-row sm:items-center" key={assignment.assignmentId}>
                <div>
                  <h3 className="font-semibold">{assignment.book.title}</h3>
                  <p className="mt-1 flex flex-wrap gap-2 text-sm text-slate-600">
                    <span>{t("classDetail.dueDate")}</span>
                    <span>{assignment.dueDate ? formatDate(assignment.dueDate) : t("studentProgress.notAvailable")}</span>
                  </p>
                  {assignment.note && (
                    <p className="mt-1 flex flex-wrap gap-2 text-sm text-slate-600">
                      <span>{t("classDetail.note")}</span>
                      <span>{assignment.note}</span>
                    </p>
                  )}
                  <p className="mt-1 flex flex-wrap gap-2 text-sm text-slate-600">
                    <span>
                      {assignment.studentIds.length === 0
                        ? t("assign.wholeClass")
                        : t("classes.students", { count: assignment.studentIds.length })}
                    </span>
                    <span>{t("classDetail.completion")}</span>
                    <span>{t("classDetail.completionPercent", { value: assignment.completionRate })}</span>
                    <span>{t("quiz:assignments.maxAttempts", { count: assignment.maxQuizAttempts })}</span>
                    <span>{t("classDetail.progressCount", {
                      completed: assignment.completedStudents,
                      total: assignment.totalStudents,
                    })}</span>
                  </p>
                </div>
                {!archived && (
                  <div className="flex shrink-0 flex-wrap gap-2">
                    <Link
                      className={buttonClass}
                      to={`/teacher/classes/${classId}/quizzes?bookId=${encodeURIComponent(assignment.book.bookId)}`}
                    >
                      {t("quiz:builder.title")}
                    </Link>
                    <Link
                      className={buttonClass}
                      to={`/teacher/classes/${classId}/assign?assignmentId=${encodeURIComponent(assignment.assignmentId)}`}
                    >
                      {t("classDetail.editAssignment")}
                    </Link>
                    <button
                      aria-label={`${t("classDetail.deleteAssignment")}: ${assignment.book.title}`}
                      className={buttonClass}
                      onClick={() => {
                        if (window.confirm(t("classDetail.deleteConfirm"))) {
                          deleteAssignmentMutation.mutate(assignment.assignmentId);
                        }
                      }}
                      type="button"
                    >
                      {t("classDetail.deleteAssignment")}
                    </button>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="mb-8 rounded-xl border border-slate-200 bg-white p-5">
        <h2 className="text-xl font-semibold">{t("quiz:classResults.title")}</h2>
        {quizResultsQuery.isPending && <PageState kind="loading" />}
        {quizResultsQuery.isError && <PageState kind="error" onRetry={() => void quizResultsQuery.refetch()} />}
        {quizResultsQuery.isSuccess && quizResultsQuery.data.length === 0 && (
          <p className="mt-3 text-slate-600">{t("quiz:classResults.empty")}</p>
        )}
        {quizResultsQuery.isSuccess && quizResultsQuery.data.length > 0 && (
          <div className="mt-4 overflow-x-auto">
            <table className="w-full min-w-[600px] text-start text-sm">
              <thead className="bg-slate-100 text-slate-700">
                <tr>
                  <th className="px-4 py-3 text-start" scope="col">{t("quiz:classResults.student")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("quiz:classResults.book")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("quiz:classResults.score")}</th>
                  <th className="px-4 py-3 text-start" scope="col">{t("quiz:classResults.completed")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {quizResultsQuery.data.map((result) => (
                  <tr key={result.attemptId}>
                    <td className="px-4 py-3">{result.studentName}</td>
                    <td className="px-4 py-3">{result.bookTitle}</td>
                    <td className="px-4 py-3">{result.score === null ? t("studentProgress.notAvailable") : t("studentProgress.scorePercent", { score: result.score })}</td>
                    <td className="px-4 py-3">{result.completedAt ? new Intl.DateTimeFormat(i18n.language, { dateStyle: "medium" }).format(new Date(result.completedAt)) : t("studentProgress.notAvailable")}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5">
        <h2 className="text-xl font-semibold">{t("classDetail.alerts")}</h2>
        {alertsQuery.isPending && <PageState kind="loading" />}
        {alertsQuery.isError && <PageState kind="error" onRetry={() => void alertsQuery.refetch()} />}
        {alertsQuery.isSuccess && alertsQuery.data.length === 0 && (
          <p className="mt-3 text-slate-600">{t("classDetail.noAlerts")}</p>
        )}
        {alertsQuery.isSuccess && alertsQuery.data.length > 0 && (
          <ul className="mt-3 divide-y divide-slate-200">
            {alertsQuery.data.map((alert) => (
              <li className="flex flex-wrap justify-between gap-2 py-3" key={alert.studentId}>
                <span className="font-medium">{alert.displayName}</span>
                <span className="flex flex-wrap gap-2 text-sm text-slate-600">
                  {alert.overdueAssignmentCount > 0 && (
                    <span>{t("classDetail.overdueCount", { count: alert.overdueAssignmentCount })}</span>
                  )}
                  {alert.inactiveDays !== null && alert.inactiveDays >= 7 && (
                    <span>{t("classDetail.inactiveDays", { count: alert.inactiveDays })}</span>
                  )}
                  {alert.lastActivityDate === null && <span>{t("classDetail.unknownActivity")}</span>}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>
    </section>
  );
}
