import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FormEvent, useState } from "react";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import {
  archiveTeacherClass,
  createTeacherClass,
  getTeacherClasses,
  regenerateJoinCode,
} from "../../api/teacherApi";
import { PageState } from "../../components/PageState";
import { TeacherNavigation } from "./TeacherNavigation";

const buttonClass =
  "rounded-md border border-slate-300 px-3 py-2 text-sm font-medium text-slate-800 hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50";

export default function TeacherClasses() {
  const { t } = useTranslation("teacher");
  const queryClient = useQueryClient();
  const [name, setName] = useState("");
  const [errorKey, setErrorKey] = useState<string | null>(null);
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [copyErrorId, setCopyErrorId] = useState<string | null>(null);
  const classesQuery = useQuery({
    queryKey: ["teacher-classes"],
    queryFn: getTeacherClasses,
  });
  const createMutation = useMutation({
    mutationFn: createTeacherClass,
    onSuccess: async () => {
      setName("");
      setErrorKey(null);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["teacher-classes"] }),
        queryClient.invalidateQueries({ queryKey: ["teacher-dashboard"] }),
      ]);
    },
    onError: () => setErrorKey("classes.createFailed"),
  });
  const regenerateMutation = useMutation({
    mutationFn: regenerateJoinCode,
    onSuccess: async () => {
      setErrorKey(null);
      await queryClient.invalidateQueries({ queryKey: ["teacher-classes"] });
    },
    onError: () => setErrorKey("classes.regenerateFailed"),
  });
  const archiveMutation = useMutation({
    mutationFn: archiveTeacherClass,
    onSuccess: async () => {
      setErrorKey(null);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["teacher-classes"] }),
        queryClient.invalidateQueries({ queryKey: ["teacher-dashboard"] }),
      ]);
    },
    onError: () => setErrorKey("classes.archiveFailed"),
  });

  function submitClass(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorKey(null);
    createMutation.mutate(name.trim());
  }

  async function copyCode(classId: string, joinCode: string) {
    try {
      await navigator.clipboard.writeText(joinCode);
      setCopiedId(classId);
      setCopyErrorId(null);
    } catch {
      setCopyErrorId(classId);
    }
  }

  if (classesQuery.isPending) return <PageState kind="loading" />;
  if (classesQuery.isError) {
    return <PageState kind="error" onRetry={() => void classesQuery.refetch()} />;
  }

  return (
    <section>
      <TeacherNavigation />
      <header className="mb-6">
        <h1 className="text-3xl font-bold">{t("classes.title")}</h1>
        <p className="mt-2 text-slate-600">{t("classes.subtitle")}</p>
      </header>

      <form className="mb-8 rounded-xl border border-slate-200 bg-white p-5 shadow-sm" onSubmit={submitClass}>
        <h2 className="text-lg font-semibold">{t("classes.createHeading")}</h2>
        <div className="mt-4 flex flex-col gap-3 sm:flex-row">
          <div className="flex-1">
            <label className="mb-1 block text-sm font-medium" htmlFor="class-name">{t("classes.nameLabel")}</label>
            <input
              autoComplete="off"
              className="w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
              id="class-name"
              maxLength={160}
              onChange={(event) => setName(event.target.value)}
              placeholder={t("classes.namePlaceholder")}
              required
              value={name}
            />
          </div>
          <button
            className="self-end rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50"
            disabled={createMutation.isPending || !name.trim()}
            type="submit"
          >
            {createMutation.isPending ? t("classes.creating") : t("classes.createButton")}
          </button>
        </div>
      </form>

      {errorKey && <p className="mb-4 text-sm text-red-700" role="alert">{t(errorKey)}</p>}
      {classesQuery.data.length === 0 ? (
        <p className="rounded-xl border border-slate-200 bg-white p-8 text-center text-slate-600">
          {t("classes.empty")}
        </p>
      ) : (
        <ul className="grid gap-5 md:grid-cols-2">
          {classesQuery.data.map((classroom) => {
            const archived = classroom.archivedAt !== null;
            return (
              <li className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm" key={classroom.id}>
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h2 className="text-xl font-semibold">
                      <Link
                        className="rounded-sm text-indigo-800 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                        to={`/teacher/classes/${classroom.id}`}
                      >
                        {classroom.name}
                      </Link>
                    </h2>
                    <p className="mt-2 text-sm text-slate-600">{t("classes.students", { count: classroom.studentCount })}</p>
                    <p className="mt-1 text-sm text-slate-600">{t("classes.assignments", { count: classroom.assignmentCount })}</p>
                  </div>
                  {archived && <span className="rounded-full bg-slate-100 px-3 py-1 text-sm">{t("classes.archived")}</span>}
                </div>
                <div className="mt-4 rounded-lg bg-slate-50 p-4">
                  <p className="text-xs font-medium uppercase tracking-wide text-slate-600">{t("classes.joinCode")}</p>
                  <p className="mt-1 font-mono text-lg font-bold tracking-widest" dir="ltr">{classroom.joinCode}</p>
                  <div className="mt-3 flex flex-wrap gap-2">
                    <button className={buttonClass} onClick={() => void copyCode(classroom.id, classroom.joinCode)} type="button">
                      {copiedId === classroom.id ? t("classes.copied") : t("classes.copyCode")}
                    </button>
                    <button
                      className={buttonClass}
                      disabled={archived || regenerateMutation.isPending}
                      onClick={() => {
                        setErrorKey(null);
                        regenerateMutation.mutate(classroom.id);
                      }}
                      type="button"
                    >
                      {t("classes.regenerateCode")}
                    </button>
                    {!archived && (
                      <button
                        className={buttonClass}
                        disabled={archiveMutation.isPending}
                        onClick={() => {
                          if (window.confirm(t("classes.archiveConfirm"))) {
                            setErrorKey(null);
                            archiveMutation.mutate(classroom.id);
                          }
                        }}
                        type="button"
                      >
                        {t("classes.archive")}
                      </button>
                    )}
                  </div>
                  {copyErrorId === classroom.id && (
                    <p className="mt-2 text-sm text-red-700" role="alert">{t("classes.copyFailed")}</p>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
