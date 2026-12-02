import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FormEvent, useEffect, useState } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { createClassAssignment, getTeacherClass, getTeacherClasses, updateClassAssignment } from "../../api/teacherApi";
import { getBookEditions, getLibrary } from "../../api/bookApi";
import { PageState } from "../../components/PageState";
import { LANGUAGES } from "../../i18n";
import type { LanguageCode } from "../../types/api";
import { TeacherNavigation } from "./TeacherNavigation";

const fieldClass =
  "w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700";

export default function TeacherAssignBook() {
  const { classId: routeClassId = "" } = useParams();
  const [searchParams] = useSearchParams();
  const assignmentId = searchParams.get("assignmentId");
  const navigate = useNavigate();
  const { t, i18n } = useTranslation("teacher");
  const queryClient = useQueryClient();
  const [classId, setClassId] = useState(routeClassId);
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [language, setLanguage] = useState<LanguageCode>(
    LANGUAGES.find((item) => item.code === i18n.language.split("-")[0])?.code ?? "en",
  );
  const [bookId, setBookId] = useState("");
  const [editionId, setEditionId] = useState("");
  const [targetMode, setTargetMode] = useState<"CLASS" | "SELECTED">("CLASS");
  const [studentIds, setStudentIds] = useState<string[]>([]);
  const [dueDate, setDueDate] = useState("");
  const [note, setNote] = useState("");
  const [maxQuizAttempts, setMaxQuizAttempts] = useState(3);
  const [errorKey, setErrorKey] = useState<string | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(search.trim()), 300);
    return () => window.clearTimeout(timer);
  }, [search]);

  const classesQuery = useQuery({
    queryKey: ["teacher-classes"],
    queryFn: getTeacherClasses,
  });
  const classQuery = useQuery({
    queryKey: ["teacher-class", classId],
    queryFn: () => getTeacherClass(classId),
    enabled: Boolean(classId),
  });
  const libraryQuery = useQuery({
    queryKey: ["teacher-library", language, debouncedSearch],
    queryFn: () => getLibrary({
      lang: language,
      q: debouncedSearch || undefined,
      page: 0,
      size: 20,
    }),
  });
  const editionsQuery = useQuery({
    queryKey: ["book-editions", bookId],
    queryFn: () => getBookEditions(bookId),
    enabled: Boolean(bookId),
  });
  const existingAssignment = classQuery.data?.assignments.find(
    (assignment) => assignment.assignmentId === assignmentId,
  );
  const saveMutation = useMutation({
    mutationFn: () => {
      const request = {
        editionId,
        dueDate: dueDate || null,
        note: note.trim() || null,
        studentIds: targetMode === "CLASS" ? null : studentIds,
        maxQuizAttempts,
      };
      return assignmentId
        ? updateClassAssignment(classId, assignmentId, request)
        : createClassAssignment(classId, request);
    },
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["teacher-class", classId] }),
        queryClient.invalidateQueries({ queryKey: ["teacher-dashboard"] }),
      ]);
      navigate(`/teacher/classes/${classId}`);
    },
    onError: () => setErrorKey("assign.saveFailed"),
  });

  useEffect(() => {
    if (!existingAssignment) return;
    setBookId(existingAssignment.book.bookId);
    setEditionId(existingAssignment.book.editionId);
    setLanguage(
      LANGUAGES.find((item) => item.code === existingAssignment.book.languageCode)?.code ?? "en",
    );
    setDueDate(existingAssignment.dueDate ?? "");
    setNote(existingAssignment.note ?? "");
    setMaxQuizAttempts(existingAssignment.maxQuizAttempts);
    setTargetMode(existingAssignment.studentIds.length > 0 ? "SELECTED" : "CLASS");
    setStudentIds(existingAssignment.studentIds);
  }, [existingAssignment]);

  function submitAssignment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorKey(null);
    if (!editionId || (targetMode === "SELECTED" && studentIds.length === 0)) {
      setErrorKey(targetMode === "SELECTED" && studentIds.length === 0
        ? "assign.studentsRequired"
        : "assign.chooseEdition");
      return;
    }
    saveMutation.mutate();
  }

  function changeClass(nextClassId: string) {
    setStudentIds([]);
    setClassId(nextClassId);
    navigate(`/teacher/classes/${nextClassId}/assign${assignmentId ? `?assignmentId=${encodeURIComponent(assignmentId)}` : ""}`);
  }

  function toggleStudent(studentId: string) {
    setStudentIds((current) => current.includes(studentId)
      ? current.filter((id) => id !== studentId)
      : [...current, studentId]);
  }

  if (classesQuery.isPending || (classId && classQuery.isPending)) return <PageState kind="loading" />;
  if (classesQuery.isError || classQuery.isError) {
    return <PageState kind="error" onRetry={() => {
      void classesQuery.refetch();
      void classQuery.refetch();
    }} />;
  }
  if (assignmentId && !existingAssignment) {
    return (
      <section>
        <TeacherNavigation />
        <PageState kind="error" />
        <p className="mt-3 text-center text-sm text-red-700">{t("assign.loadFailed")}</p>
      </section>
    );
  }

  const activeClasses = classesQuery.data.filter((classroom) => classroom.archivedAt === null);
  const selectedClass = classQuery.data?.classroom;
  const archived = selectedClass?.archivedAt !== null;

  return (
    <section>
      <TeacherNavigation />
      <Link className="mb-4 inline-block text-sm font-medium text-indigo-700 underline" to={`/teacher/classes/${classId}`}>
        {t("classDetail.backToClasses")}
      </Link>
      <header className="mb-6">
        <h1 className="text-3xl font-bold">{t(assignmentId ? "assign.editTitle" : "assign.title")}</h1>
      </header>
      <form className="space-y-6" onSubmit={submitAssignment}>
        <section className="rounded-xl border border-slate-200 bg-white p-5">
          <label className="mb-2 block text-sm font-medium" htmlFor="assignment-class">{t("assign.classLabel")}</label>
          <select
            className={fieldClass}
            disabled={Boolean(assignmentId)}
            id="assignment-class"
            onChange={(event) => changeClass(event.target.value)}
            value={classId}
          >
            <option value="">{t("assign.selectClass")}</option>
            {activeClasses.map((classroom) => (
              <option key={classroom.id} value={classroom.id}>{classroom.name}</option>
            ))}
          </select>
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5">
          <h2 className="text-lg font-semibold">{t("assign.bookLabel")}</h2>
          <div className="mt-4 grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-sm font-medium" htmlFor="book-search">{t("assign.searchLabel")}</label>
              <input
                autoComplete="off"
                className={fieldClass}
                id="book-search"
                onChange={(event) => setSearch(event.target.value)}
                placeholder={t("assign.searchPlaceholder")}
                type="search"
                value={search}
              />
            </div>
            <div>
              <label className="mb-1 block text-sm font-medium" htmlFor="book-language">{t("assign.languageLabel")}</label>
              <select
                className={fieldClass}
                id="book-language"
                onChange={(event) => setLanguage(event.target.value as LanguageCode)}
                value={language}
              >
                {LANGUAGES.map((item) => <option key={item.code} value={item.code}>{item.nativeName}</option>)}
              </select>
            </div>
          </div>
          {libraryQuery.isPending && <PageState kind="loading" />}
          {libraryQuery.isError && <PageState kind="error" onRetry={() => void libraryQuery.refetch()} />}
          {libraryQuery.isSuccess && libraryQuery.data.content.length === 0 && (
            <p className="mt-4 text-slate-600">{t("assign.noBooks")}</p>
          )}
          {libraryQuery.isSuccess && libraryQuery.data.content.length > 0 && (
            <ul className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {libraryQuery.data.content.map((book) => (
                <li key={book.bookId}>
                  <button
                    aria-pressed={bookId === book.bookId}
                    className={`h-full w-full rounded-lg border p-4 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700 ${
                      bookId === book.bookId ? "border-indigo-700 bg-indigo-50" : "border-slate-300 hover:bg-slate-50"
                    }`}
                    onClick={() => {
                      setBookId(book.bookId);
                      setEditionId("");
                    }}
                    type="button"
                  >
                    <span className="block font-semibold">{book.title}</span>
                    <span className="mt-1 block text-sm text-slate-600">{book.readingLevel}</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
          {bookId && (
            <div className="mt-5">
              <label className="mb-1 block text-sm font-medium" htmlFor="book-edition">{t("assign.editionLabel")}</label>
              {editionsQuery.isPending && <PageState kind="loading" />}
              {editionsQuery.isError && <PageState kind="error" onRetry={() => void editionsQuery.refetch()} />}
              {editionsQuery.isSuccess && (
                <select
                  className={fieldClass}
                  id="book-edition"
                  onChange={(event) => setEditionId(event.target.value)}
                  required
                  value={editionId}
                >
                  <option value="">{t("assign.chooseEdition")}</option>
                  {editionsQuery.data.map((edition) => (
                    <option key={edition.editionId} value={edition.editionId}>
                      {t("assign.editionOption", {
                        language: LANGUAGES.find((item) => item.code === edition.languageCode)?.nativeName ?? edition.languageCode,
                        title: edition.title,
                      })}
                    </option>
                  ))}
                </select>
              )}
            </div>
          )}
          {!bookId && <p className="mt-4 text-sm text-slate-600">{t("assign.chooseBookPrompt")}</p>}
        </section>

        {selectedClass && (
          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <fieldset disabled={archived}>
              <legend className="text-lg font-semibold">{t("assign.targetLabel")}</legend>
              <div className="mt-3 flex flex-wrap gap-5">
                <label className="inline-flex items-center gap-2">
                  <input
                    checked={targetMode === "CLASS"}
                    name="assignment-target"
                    onChange={() => setTargetMode("CLASS")}
                    type="radio"
                    value="CLASS"
                  />
                  {t("assign.wholeClass")}
                </label>
                <label className="inline-flex items-center gap-2">
                  <input
                    checked={targetMode === "SELECTED"}
                    name="assignment-target"
                    onChange={() => setTargetMode("SELECTED")}
                    type="radio"
                    value="SELECTED"
                  />
                  {t("assign.selectedStudents")}
                </label>
              </div>
              {targetMode === "SELECTED" && (
                <fieldset className="mt-4 rounded-lg border border-slate-200 p-4">
                  <legend className="px-1 text-sm font-medium">{t("assign.pickStudents")}</legend>
                  {selectedClass && classQuery.data?.students.length === 0 && (
                    <p className="text-sm text-slate-600">{t("classDetail.noStudents")}</p>
                  )}
                  {classQuery.data?.students.map((student) => (
                    <label className="flex items-center gap-2 py-2" key={student.studentId}>
                      <input
                        checked={studentIds.includes(student.studentId)}
                        onChange={() => toggleStudent(student.studentId)}
                        type="checkbox"
                        value={student.studentId}
                      />
                      <span>{student.displayName}</span>
                      <span className="text-sm text-slate-600">{student.email}</span>
                    </label>
                  ))}
                </fieldset>
              )}
            </fieldset>
          </section>
        )}

        <section className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <label className="mb-1 block text-sm font-medium" htmlFor="assignment-due-date">{t("assign.dueDateLabel")}</label>
              <input
                className={fieldClass}
                id="assignment-due-date"
                onChange={(event) => setDueDate(event.target.value)}
                type="date"
                value={dueDate}
              />
            </div>
            <div>
              <label className="mb-1 block text-sm font-medium" htmlFor="assignment-max-quiz-attempts">{t("assign.maxQuizAttempts")}</label>
              <input
                className={fieldClass}
                id="assignment-max-quiz-attempts"
                max={20}
                min={1}
                onChange={(event) => setMaxQuizAttempts(Number(event.target.value))}
                required
                type="number"
                value={maxQuizAttempts}
              />
            </div>
            <div>
              <label className="mb-1 block text-sm font-medium" htmlFor="assignment-note">{t("assign.noteLabel")}</label>
              <textarea
                className={fieldClass}
                id="assignment-note"
                maxLength={2000}
                onChange={(event) => setNote(event.target.value)}
                placeholder={t("assign.notePlaceholder")}
                rows={3}
                value={note}
              />
            </div>
          </div>
          {errorKey && <p className="mt-3 text-sm text-red-700" role="alert">{t(errorKey)}</p>}
          <div className="mt-5 flex flex-wrap gap-3">
            <button
              className="rounded-md bg-indigo-700 px-5 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50"
              disabled={saveMutation.isPending || !selectedClass || archived}
              type="submit"
            >
              {saveMutation.isPending ? t("assign.saving") : t(assignmentId ? "assign.update" : "assign.save")}
            </button>
            <Link className="rounded-md border border-slate-300 px-5 py-2 font-medium hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700" to={`/teacher/classes/${classId}`}>
              {t("assign.cancel")}
            </Link>
          </div>
        </section>
      </form>
    </section>
  );
}
