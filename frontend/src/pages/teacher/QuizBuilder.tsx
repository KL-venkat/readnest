import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState, type FormEvent } from "react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { createTeacherQuiz, getTeacherClass, getTeacherQuizEditor, updateTeacherQuiz, type QuizWriteRequest } from "../../api/teacherApi";
import { PageState } from "../../components/PageState";
import { LANGUAGES } from "../../i18n";
import type { LanguageCode, QuizEditorQuestion, QuizQuestionType, QuizTranslation } from "../../types/api";
import { TeacherNavigation } from "./TeacherNavigation";

const fieldClass =
  "w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700";

function emptyQuestion(sortOrder: number): QuizEditorQuestion {
  return {
    questionId: null,
    type: "MULTIPLE_CHOICE",
    correctOptionIndex: 0,
    sortOrder,
    translations: {},
  };
}

function blankTranslation(optionCount: number): QuizTranslation {
  return { questionText: "", explanation: "", options: Array.from({ length: optionCount }, () => "") };
}

function completeTranslation(translation: QuizTranslation | undefined): translation is QuizTranslation {
  return Boolean(
    translation?.questionText.trim()
    && translation.explanation.trim()
    && translation.options.length >= 2
    && translation.options.every((option) => option.trim()),
  );
}

export default function TeacherQuizBuilder() {
  const { classId = "" } = useParams();
  const [searchParams] = useSearchParams();
  const { t } = useTranslation("quiz");
  const queryClient = useQueryClient();
  const [assignmentId, setAssignmentId] = useState("");
  const [language, setLanguage] = useState<LanguageCode>("en");
  const [questions, setQuestions] = useState<QuizEditorQuestion[]>([]);
  const [feedback, setFeedback] = useState<"saved" | "error" | "invalid" | null>(null);

  const classQuery = useQuery({
    queryKey: ["teacher-class", classId],
    queryFn: () => getTeacherClass(classId),
    enabled: Boolean(classId),
  });
  const assignments = classQuery.data?.assignments ?? [];
  useEffect(() => {
    if (assignments.length === 0 || assignmentId) return;
    const bookId = searchParams.get("bookId");
    const selected = assignments.find((assignment) => assignment.book.bookId === bookId) ?? assignments[0];
    setAssignmentId(selected.assignmentId);
  }, [assignmentId, assignments, searchParams]);
  const selectedAssignment = assignments.find((assignment) => assignment.assignmentId === assignmentId);
  const editorQuery = useQuery({
    queryKey: ["teacher-quiz-editor", classId, selectedAssignment?.book.bookId],
    queryFn: () => getTeacherQuizEditor(classId, selectedAssignment!.book.bookId),
    enabled: Boolean(classId && selectedAssignment),
  });

  useEffect(() => {
    if (!editorQuery.data) return;
    setQuestions(
      editorQuery.data.questions.length > 0
        ? editorQuery.data.questions.map((question) => ({ ...question }))
        : [emptyQuestion(0)],
    );
    setFeedback(null);
  }, [editorQuery.data]);

  const saveMutation = useMutation({
    mutationFn: (request: QuizWriteRequest) => {
      const quizId = editorQuery.data?.quizId;
      return quizId
        ? updateTeacherQuiz(classId, quizId, request)
        : createTeacherQuiz(classId, request);
    },
    onSuccess: async (editor) => {
      setQuestions(editor.questions.map((question) => ({ ...question })));
      setFeedback("saved");
      await queryClient.invalidateQueries({ queryKey: ["teacher-quiz-editor", classId] });
      await queryClient.invalidateQueries({ queryKey: ["teacher-class-quiz-results", classId] });
    },
    onError: () => setFeedback("error"),
  });

  function updateQuestion(index: number, update: (question: QuizEditorQuestion) => QuizEditorQuestion) {
    setQuestions((current) => current.map((question, itemIndex) => itemIndex === index ? update(question) : question));
    setFeedback(null);
  }

  function updateTranslation(index: number, field: keyof Omit<QuizTranslation, "options">, value: string) {
    updateQuestion(index, (question) => {
      const optionCount = question.translations.en?.options.length
        ?? question.translations[language]?.options.length
        ?? 2;
      const translation = question.translations[language] ?? blankTranslation(optionCount);
      return {
        ...question,
        translations: {
          ...question.translations,
          [language]: { ...translation, [field]: value },
        },
      };
    });
  }

  function updateOption(questionIndex: number, optionIndex: number, value: string) {
    updateQuestion(questionIndex, (question) => {
      const count = question.translations.en?.options.length
        ?? question.translations[language]?.options.length
        ?? 2;
      const translation = question.translations[language] ?? blankTranslation(count);
      const options = Array.from({ length: count }, (_, index) => translation.options[index] ?? "");
      options[optionIndex] = value;
      return {
        ...question,
        translations: { ...question.translations, [language]: { ...translation, options } },
      };
    });
  }

  function addOption(questionIndex: number) {
    updateQuestion(questionIndex, (question) => {
      const count = question.translations.en?.options.length
        ?? question.translations[language]?.options.length
        ?? 2;
      if (count >= 6) return question;
      const translations = { ...question.translations };
      for (const [code, translation] of Object.entries(translations)) {
        if (translation) {
          translations[code as LanguageCode] = { ...translation, options: [...translation.options, ""] };
        }
      }
      if (!translations[language]) translations[language] = blankTranslation(count + 1);
      return { ...question, translations };
    });
  }

  function removeOption(questionIndex: number, optionIndex: number) {
    updateQuestion(questionIndex, (question) => {
      const translations = { ...question.translations };
      for (const [code, translation] of Object.entries(translations)) {
        if (translation) {
          translations[code as LanguageCode] = {
            ...translation,
            options: translation.options.filter((_, index) => index !== optionIndex),
          };
        }
      }
      const count = question.translations.en?.options.length ?? question.translations[language]?.options.length ?? 2;
      if (!translations[language]) translations[language] = blankTranslation(Math.max(2, count - 1));
      return {
        ...question,
        correctOptionIndex: question.correctOptionIndex > optionIndex
          ? question.correctOptionIndex - 1
          : Math.min(question.correctOptionIndex, Math.max(0, count - 2)),
        translations,
      };
    });
  }

  function changeQuestionType(index: number, type: QuizQuestionType) {
    updateQuestion(index, (question) => {
      if (type === "TRUE_FALSE") {
        const translations = { ...question.translations };
        for (const [code, translation] of Object.entries(translations)) {
          if (translation) translations[code as LanguageCode] = { ...translation, options: translation.options.slice(0, 2) };
        }
        return { ...question, type, correctOptionIndex: Math.min(question.correctOptionIndex, 1), translations };
      }
      return { ...question, type };
    });
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFeedback(null);
    if (!selectedAssignment || questions.length === 0) {
      setFeedback("invalid");
      return;
    }
    const sanitizedQuestions = questions.map((question, sortOrder) => {
      const translations: Partial<Record<LanguageCode, QuizTranslation>> = {};
      for (const item of LANGUAGES) {
        const translation = question.translations[item.code];
        if (completeTranslation(translation)) translations[item.code] = translation;
      }
      return {
        type: question.type,
        correctOptionIndex: question.correctOptionIndex,
        sortOrder,
        translations,
      };
    });
    if (sanitizedQuestions.some((question) => !("en" in question.translations))) {
      setFeedback("invalid");
      return;
    }
    saveMutation.mutate({
      editionId: selectedAssignment.book.editionId,
      questions: sanitizedQuestions,
    });
  }

  if (classQuery.isPending) return <PageState kind="loading" />;
  if (classQuery.isError) return <PageState kind="error" onRetry={() => void classQuery.refetch()} />;
  if (assignments.length === 0) {
    return (
      <section>
        <TeacherNavigation />
        <h1 className="text-3xl font-bold">{t("builder.title")}</h1>
        <p className="mt-4 rounded-xl border border-dashed border-slate-300 p-8 text-center text-slate-600">{t("builder.empty")}</p>
      </section>
    );
  }
  if (!selectedAssignment || editorQuery.isPending) return <PageState kind="loading" />;
  if (editorQuery.isError) return <PageState kind="error" onRetry={() => void editorQuery.refetch()} />;

  return (
    <section>
      <TeacherNavigation />
      <Link className="mb-4 inline-block text-sm font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" to={`/teacher/classes/${classId}`}>
        {t("classResults.backToClass")}
      </Link>
      <header className="mb-6">
        <h1 className="text-3xl font-bold">{t("builder.title")}</h1>
        <p className="mt-2 text-slate-600">{t("builder.description")}</p>
        <p className="mt-2 font-semibold">{editorQuery.data.bookTitle}</p>
      </header>
      <form className="space-y-6" onSubmit={submit}>
        <section className="rounded-xl border border-slate-200 bg-white p-5">
          <label className="mb-2 block text-sm font-medium" htmlFor="quiz-assignment">{t("builder.book")}</label>
          <select
            className={fieldClass}
            id="quiz-assignment"
            onChange={(event) => {
              setAssignmentId(event.target.value);
              setQuestions([]);
              setFeedback(null);
            }}
            value={assignmentId}
          >
            {assignments.map((assignment) => (
              <option key={assignment.assignmentId} value={assignment.assignmentId}>
                {t("builder.assignmentLabel", {
                  book: assignment.book.title,
                  language: LANGUAGES.find((item) => item.code === assignment.book.languageCode)?.nativeName ?? assignment.book.languageCode,
                })}
              </option>
            ))}
          </select>
          <p className="mt-2 text-sm text-slate-600">{t("builder.chooseEdition")}</p>
          <div className="mt-5">
            <p className="mb-2 text-sm font-medium">{t("builder.language")}</p>
            <div aria-label={t("builder.language")} className="flex flex-wrap gap-2" role="tablist">
              {LANGUAGES.map((item) => (
                <button
                  aria-selected={language === item.code}
                  className={`rounded-md border px-3 py-2 text-sm focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700 ${
                    language === item.code ? "border-indigo-700 bg-indigo-50 font-semibold text-indigo-900" : "border-slate-300"
                  }`}
                  id={`translation-tab-${item.code}`}
                  key={item.code}
                  onClick={() => setLanguage(item.code)}
                  role="tab"
                  type="button"
                >
                  {item.nativeName}
                </button>
              ))}
            </div>
          </div>
          <p className="mt-2 text-sm text-slate-600">{t("builder.translationsHint")}</p>
        </section>

        {questions.map((question, questionIndex) => {
          const optionCount = question.translations.en?.options.length
            ?? question.translations[language]?.options.length
            ?? 2;
          const translation = question.translations[language] ?? blankTranslation(optionCount);
          return (
            <section className="rounded-xl border border-slate-200 bg-white p-5" key={question.questionId ?? `question-${questionIndex}`}>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h2 className="text-lg font-semibold">{t("builder.question", { number: questionIndex + 1 })}</h2>
                {questions.length > 1 && (
                  <button
                    className="text-sm font-medium text-red-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-red-700"
                    onClick={() => setQuestions((current) => current.filter((_, index) => index !== questionIndex).map((item, index) => ({ ...item, sortOrder: index })))}
                    type="button"
                  >
                    {t("builder.removeQuestion")}
                  </button>
                )}
              </div>
              <div className="mt-4 grid gap-4 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-sm font-medium" htmlFor={`question-type-${questionIndex}`}>{t("builder.questionType")}</label>
                  <select
                    className={fieldClass}
                    id={`question-type-${questionIndex}`}
                    onChange={(event) => changeQuestionType(questionIndex, event.target.value as QuizQuestionType)}
                    value={question.type}
                  >
                    <option value="MULTIPLE_CHOICE">{t("builder.multipleChoice")}</option>
                    <option value="TRUE_FALSE">{t("builder.trueFalse")}</option>
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-sm font-medium" htmlFor={`question-correct-${questionIndex}`}>{t("builder.correctAnswer")}</label>
                  <select
                    className={fieldClass}
                    id={`question-correct-${questionIndex}`}
                    onChange={(event) => updateQuestion(questionIndex, (current) => ({ ...current, correctOptionIndex: Number(event.target.value) }))}
                    value={question.correctOptionIndex}
                  >
                    {Array.from({ length: optionCount }, (_, index) => (
                      <option key={index} value={index}>{t("builder.option", { number: index + 1 })}</option>
                    ))}
                  </select>
                </div>
              </div>
              <label className="mb-1 mt-4 block text-sm font-medium" htmlFor={`question-text-${questionIndex}`}>{t("builder.questionText")}</label>
              <textarea
                className={fieldClass}
                id={`question-text-${questionIndex}`}
                maxLength={2000}
                onChange={(event) => updateTranslation(questionIndex, "questionText", event.target.value)}
                rows={2}
                value={translation.questionText}
              />
              <fieldset aria-labelledby={`question-options-${questionIndex}`} className="mt-4">
                <legend className="text-sm font-medium" id={`question-options-${questionIndex}`}>{t("builder.options")}</legend>
                <div className="mt-2 grid gap-3 sm:grid-cols-2">
                  {Array.from({ length: optionCount }, (_, optionIndex) => (
                    <div className="flex items-end gap-2" key={optionIndex}>
                      <label className="flex-1 text-sm font-medium" htmlFor={`question-${questionIndex}-option-${optionIndex}`}>
                        <span className="mb-1 block">{t("builder.option", { number: optionIndex + 1 })}</span>
                        <input
                          className={fieldClass}
                          id={`question-${questionIndex}-option-${optionIndex}`}
                          maxLength={500}
                          onChange={(event) => updateOption(questionIndex, optionIndex, event.target.value)}
                          value={translation.options[optionIndex] ?? ""}
                        />
                      </label>
                      {question.type === "MULTIPLE_CHOICE" && optionCount > 2 && (
                        <button
                          aria-label={`${t("builder.removeOption")}: ${t("builder.option", { number: optionIndex + 1 })}`}
                          className="rounded-md border border-slate-300 px-3 py-2 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                          onClick={() => removeOption(questionIndex, optionIndex)}
                          type="button"
                        >
                          {t("builder.removeOption")}
                        </button>
                      )}
                    </div>
                  ))}
                </div>
                {question.type === "MULTIPLE_CHOICE" && optionCount < 6 && (
                  <button
                    className="mt-3 text-sm font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                    onClick={() => addOption(questionIndex)}
                    type="button"
                  >
                    {t("builder.addOption")}
                  </button>
                )}
              </fieldset>
              <label className="mb-1 mt-4 block text-sm font-medium" htmlFor={`question-explanation-${questionIndex}`}>{t("builder.explanation")}</label>
              <textarea
                className={fieldClass}
                id={`question-explanation-${questionIndex}`}
                maxLength={4000}
                onChange={(event) => updateTranslation(questionIndex, "explanation", event.target.value)}
                rows={3}
                value={translation.explanation}
              />
            </section>
          );
        })}
        <div className="flex flex-wrap gap-3">
          <button
            className="rounded-md border border-slate-300 px-4 py-2 font-medium hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
            onClick={() => setQuestions((current) => [...current, emptyQuestion(current.length)])}
            type="button"
          >
            {t("builder.addQuestion")}
          </button>
          <button className="rounded-md bg-indigo-700 px-5 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50" disabled={saveMutation.isPending || questions.length === 0} type="submit">
            {saveMutation.isPending ? t("builder.saving") : t("builder.save")}
          </button>
        </div>
        {feedback && (
          <p className={`text-sm ${feedback === "error" || feedback === "invalid" ? "text-red-700" : "text-emerald-800"}`} role={feedback === "error" || feedback === "invalid" ? "alert" : "status"}>
            {t(`builder.${feedback === "invalid" ? "invalid" : feedback === "error" ? "saveFailed" : "saved"}`)}
          </p>
        )}
      </form>
    </section>
  );
}
