import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getStudentAssignments, joinStudentClass } from "../../api/studentApi";
import { PageState } from "../../components/PageState";

export default function MyAssignments() {
  const { t, i18n } = useTranslation("assignments");
  const queryClient = useQueryClient();
  const [joinCode, setJoinCode] = useState("");
  const [joinedClass, setJoinedClass] = useState("");
  const assignmentsQuery = useQuery({
    queryKey: ["student-assignments"],
    queryFn: getStudentAssignments,
  });
  const joinMutation = useMutation({
    mutationFn: joinStudentClass,
    onSuccess: async (classroom) => {
      setJoinCode("");
      setJoinedClass(classroom.className);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["student-assignments"] }),
        queryClient.invalidateQueries({ queryKey: ["student-home"] }),
      ]);
    },
  });

  function submitJoinCode(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setJoinedClass("");
    joinMutation.mutate(joinCode.trim());
  }

  if (assignmentsQuery.isPending) return <PageState kind="loading" />;
  if (assignmentsQuery.isError) return <PageState kind="error" onRetry={() => void assignmentsQuery.refetch()} />;

  const formatDate = (date: string | null) => date
    ? new Intl.DateTimeFormat(i18n.language, { dateStyle: "long" }).format(new Date(`${date}T00:00:00`))
    : t("noDueDate");

  return (
    <section>
      <header className="mb-6">
        <h1 className="text-3xl font-bold">{t("title")}</h1>
        <p className="mt-2 text-slate-600">{t("subtitle")}</p>
      </header>
      <form className="mb-8 rounded-xl border border-slate-200 bg-white p-5" onSubmit={submitJoinCode}>
        <h2 className="text-lg font-semibold">{t("joinClassTitle")}</h2>
        <p className="mt-1 text-sm text-slate-600">{t("joinClassDescription")}</p>
        <div className="mt-4 flex flex-col gap-3 sm:flex-row">
          <div className="flex-1">
            <label className="mb-1 block text-sm font-medium" htmlFor="class-join-code">{t("joinCodeLabel")}</label>
            <input
              autoComplete="off"
              className="w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
              dir="ltr"
              id="class-join-code"
              maxLength={16}
              onChange={(event) => setJoinCode(event.target.value)}
              placeholder={t("joinCodePlaceholder")}
              required
              value={joinCode}
            />
          </div>
          <button
            className="self-end rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50"
            disabled={joinMutation.isPending}
            type="submit"
          >
            {t("joinClassButton")}
          </button>
        </div>
        {joinedClass && <p className="mt-3 text-sm text-green-800" role="status">{t("joinSuccess", { className: joinedClass })}</p>}
        {joinMutation.isError && <p className="mt-3 text-sm text-red-700" role="alert">{t("joinError")}</p>}
      </form>
      {assignmentsQuery.data.length === 0 ? (
        <p className="rounded-xl border border-slate-200 bg-white p-8 text-center text-slate-600">{t("empty")}</p>
      ) : (
        <ul className="space-y-4">
          {assignmentsQuery.data.map((assignment) => (
            <li className="flex flex-col justify-between gap-4 rounded-xl border border-slate-200 bg-white p-5 sm:flex-row sm:items-center" key={assignment.assignmentId}>
              <div>
                <h2 className="text-lg font-semibold">{assignment.book.title}</h2>
                <p className="mt-1 text-sm text-slate-600">{assignment.className}</p>
                <p className="mt-1 text-sm text-slate-600">{t("dueDateValue", { date: formatDate(assignment.dueDate) })}</p>
                {assignment.note && (
                  <p className="mt-2 flex flex-wrap gap-2 text-sm text-slate-700">
                    <span>{t("assignmentNote")}</span>
                    <span>{assignment.note}</span>
                  </p>
                )}
              </div>
              <div className="flex flex-wrap items-center gap-4">
                <span className="rounded-full bg-slate-100 px-3 py-1 text-sm text-slate-800">
                  {t(`status.${assignment.status}`)}
                </span>
                <Link
                  className="rounded-md bg-indigo-700 px-4 py-2 font-medium text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700"
                  to={`/books/${assignment.book.bookId}?assignmentId=${encodeURIComponent(assignment.assignmentId)}`}
                >
                  {t("openBook")}
                </Link>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
