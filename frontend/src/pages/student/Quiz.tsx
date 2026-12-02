import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getStudentQuizAttempt, getStudentQuizzes, startStudentQuizAttempt, submitStudentQuizAttempt } from "../../api/quizApi";
import { useBadgeToast } from "../../components/BadgeToast";
import { PageState } from "../../components/PageState";
import { LANGUAGES } from "../../i18n";

const buttonClass =
  "rounded-md border border-slate-300 px-4 py-2 font-medium hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:cursor-not-allowed disabled:opacity-50";
const primaryButtonClass =
  "rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:cursor-not-allowed disabled:opacity-50";

export default function StudentQuizPage() {
  const { quizId } = useParams<{ quizId: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const attemptId = searchParams.get("attemptId");
  const assignmentId = searchParams.get("assignmentId");
  const { t, i18n } = useTranslation("quiz");
  const queryClient = useQueryClient();
  const showBadges = useBadgeToast();
  const [questionIndex, setQuestionIndex] = useState(0);
  const [answers, setAnswers] = useState<Record<string, number>>({});
  const catalogQuery = useQuery({
    queryKey: ["student-quizzes", i18n.language],
    queryFn: getStudentQuizzes,
  });
  const attemptQuery = useQuery({
    queryKey: ["student-quiz-attempt", attemptId],
    queryFn: () => getStudentQuizAttempt(attemptId!),
    enabled: Boolean(attemptId),
  });
  const startMutation = useMutation({
    mutationFn: () => startStudentQuizAttempt(quizId!, assignmentId),
    onSuccess: (attempt) => {
      queryClient.setQueryData(["student-quiz-attempt", attempt.attemptId], attempt);
      void queryClient.invalidateQueries({ queryKey: ["student-quizzes"] });
      setQuestionIndex(0);
      setAnswers({});
      setSearchParams((current) => {
        const next = new URLSearchParams(current);
        next.set("attemptId", attempt.attemptId);
        return next;
      }, { replace: true });
    },
  });
  const submitMutation = useMutation({
    mutationFn: () => {
      if (!attemptId) throw new Error("Cannot submit a quiz without an active attempt.");
      const currentAttempt = attemptQuery.data;
      if (!currentAttempt) throw new Error("The quiz attempt has not loaded.");
      return submitStudentQuizAttempt(attemptId, currentAttempt.questions.map((question) => ({
        questionId: question.questionId,
        selectedOptionIndex: answers[question.questionId],
      })));
    },
    onSuccess: (attempt) => {
      queryClient.setQueryData(["student-quiz-attempt", attempt.attemptId], attempt);
      void queryClient.invalidateQueries({ queryKey: ["student-quizzes"] });
      showBadges(attempt.newlyEarnedBadgeCodes);
    },
  });

  useEffect(() => {
    if (!quizId || attemptId || startMutation.isPending || startMutation.isSuccess) return;
    startMutation.mutate();
  }, [attemptId, quizId, startMutation]);

  const attempt = attemptQuery.data;
  const questions = useMemo(
    () => [...(attempt?.questions ?? [])].sort((left, right) => left.sortOrder - right.sortOrder),
    [attempt?.questions],
  );
  const currentQuestion = questions[questionIndex];
  const selectedLanguage = i18n.language.split("-")[0];
  const usedLanguage = attempt?.languageUsed;
  const languageName = LANGUAGES.find((item) => item.code === usedLanguage)?.nativeName ?? usedLanguage;
  const languageFallback = Boolean(usedLanguage && usedLanguage !== selectedLanguage);

  function retake() {
    setAnswers({});
    setQuestionIndex(0);
    submitMutation.reset();
    startMutation.reset();
    setSearchParams((current) => {
      const next = new URLSearchParams(current);
      next.delete("attemptId");
      return next;
    });
  }

  if (!quizId) {
    if (catalogQuery.isPending) return <PageState kind="loading" />;
    if (catalogQuery.isError) return <PageState kind="error" onRetry={() => void catalogQuery.refetch()} />;
    const quizzes = catalogQuery.data ?? [];
    return (
      <section>
        <h1 className="text-3xl font-bold">{t("catalog.title")}</h1>
        <p className="mt-2 text-slate-600">{t("catalog.description")}</p>
        {quizzes.length === 0 ? (
          <p className="mt-6 rounded-xl border border-dashed border-slate-300 p-8 text-center text-slate-600">
            {t("catalog.empty")}
          </p>
        ) : (
          <ul className="mt-6 grid gap-4 md:grid-cols-2">
            {quizzes.map((quiz) => (
              <li className="rounded-xl border border-slate-200 bg-white p-5" key={quiz.quizId}>
                <h2 className="text-xl font-semibold">{quiz.bookTitle}</h2>
                <p className="mt-2 text-sm text-slate-600">{t("catalog.questionCount", { count: quiz.questionCount })}</p>
                <p className="mt-1 text-sm text-slate-600">
                  {quiz.attemptsRemaining === null
                    ? t("catalog.unlimitedAttempts")
                    : quiz.attemptsRemaining > 0
                      ? t("catalog.attemptsRemaining", { count: quiz.attemptsRemaining })
                      : t("catalog.noAttempts")}
                </p>
                <div className="mt-4 flex flex-wrap gap-3">
                  {quiz.attemptsRemaining !== 0 && (
                    <Link
                      className={primaryButtonClass}
                      to={`/quiz/${quiz.quizId}${quiz.assignmentId ? `?assignmentId=${encodeURIComponent(quiz.assignmentId)}` : ""}`}
                    >
                      {t("catalog.start")}
                    </Link>
                  )}
                  <Link className={`${buttonClass} inline-flex`} to={`/books/${quiz.bookId}${quiz.assignmentId ? `?assignmentId=${encodeURIComponent(quiz.assignmentId)}` : ""}`}>
                    {t("catalog.viewBook")}
                  </Link>
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>
    );
  }

  if (startMutation.isError) {
    return (
      <section className="mx-auto max-w-2xl rounded-xl border border-red-200 bg-white p-6 text-center">
        <p className="text-red-800" role="alert">{t("attempt.startFailed")}</p>
        <button className={`${primaryButtonClass} mt-4`} onClick={() => {
          startMutation.reset();
          startMutation.mutate();
        }} type="button">{t("attempt.retry")}</button>
      </section>
    );
  }
  if (!attemptId || attemptQuery.isPending) return <PageState kind="loading" />;
  if (attemptQuery.isError) {
    return (
      <section className="mx-auto max-w-2xl rounded-xl border border-red-200 bg-white p-6 text-center">
        <p className="text-red-800" role="alert">{t("attempt.loadFailed")}</p>
        <button className={`${buttonClass} mt-4`} onClick={() => void attemptQuery.refetch()} type="button">{t("attempt.retry")}</button>
      </section>
    );
  }
  if (!attempt) return <PageState kind="error" />;

  if (attempt.completed) {
    return (
      <section className="mx-auto max-w-3xl">
        <header className="rounded-2xl bg-indigo-950 p-6 text-white sm:p-8">
          <h1 className="text-3xl font-bold">{t("results.title")}</h1>
          <p className="mt-3 text-xl">{t("results.score", { score: attempt.score ?? 0 })}</p>
          {attempt.timeTakenSeconds !== null && (
            <p className="mt-1 text-indigo-100">{t("results.time", { seconds: attempt.timeTakenSeconds })}</p>
          )}
          {languageFallback && <p className="mt-3 text-sm text-indigo-100">{t("attempt.fallbackNotice", { language: languageName })}</p>}
        </header>
        <ol className="mt-6 space-y-4">
          {[...attempt.results].sort((left, right) => left.sortOrder - right.sortOrder).map((result, index) => (
            <li className="rounded-xl border border-slate-200 bg-white p-5" key={result.questionId}>
              <h2 className="font-semibold">{t("results.numberedQuestion", { number: index + 1, question: result.questionText })}</h2>
              <p className={`mt-3 font-medium ${result.correct ? "text-emerald-800" : "text-rose-800"}`}>
                {t(result.correct ? "results.correctSelected" : "results.incorrectSelected", {
                  answer: result.options[result.selectedOptionIndex],
                })}
              </p>
              {!result.correct && (
                <p className="mt-2 text-sm text-slate-700">
                  {t("results.correctAnswer", { answer: result.options[result.correctOptionIndex] })}
                </p>
              )}
              <p className="mt-3 text-sm text-slate-700">
                {t("results.explanationValue", { explanation: result.explanation })}
              </p>
            </li>
          ))}
        </ol>
        <div className="mt-6 flex flex-wrap gap-3">
          {attemptsMayContinue(searchParams.get("assignmentId"), catalogQuery.data, quizId) ? (
            <button className={primaryButtonClass} onClick={retake} type="button">{t("results.retake")}</button>
          ) : searchParams.get("assignmentId") ? (
            <p className="self-center text-sm text-slate-600">{t("results.retakeUnavailable")}</p>
          ) : null}
          <Link className={`${buttonClass} inline-flex`} to="/quiz">{t("attempt.returnToQuizzes")}</Link>
        </div>
      </section>
    );
  }

  if (!currentQuestion) {
    return <p className="rounded-lg border border-red-200 bg-white p-5 text-red-800" role="alert">{t("attempt.loadFailed")}</p>;
  }
  const hasAllAnswers = questions.every((question) => answers[question.questionId] !== undefined);
  const currentAnswer = answers[currentQuestion.questionId];

  return (
    <section className="mx-auto max-w-3xl">
      <header className="mb-6">
        <Link className="font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" to="/quiz">
          {t("attempt.returnToQuizzes")}
        </Link>
        <h1 className="mt-3 text-3xl font-bold">{t("attempt.title")}</h1>
        <p className="mt-2 text-sm text-slate-600">{t("attempt.languageUsed", { language: languageName })}</p>
        {languageFallback && (
          <p className="mt-2 rounded-md bg-amber-50 p-3 text-sm text-amber-950" role="status">
            {t("attempt.fallbackNotice", { language: languageName })}
          </p>
        )}
      </header>
      <div
        aria-label={t("attempt.questionProgress", { current: questionIndex + 1, count: questions.length })}
        aria-valuemax={questions.length}
        aria-valuemin={1}
        aria-valuenow={questionIndex + 1}
        className="mb-5 h-2 overflow-hidden rounded-full bg-slate-200"
        role="progressbar"
      >
        <div className="h-full bg-indigo-700 transition-[width]" style={{ width: `${((questionIndex + 1) / questions.length) * 100}%` }} />
      </div>
      <div className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-8">
        <p aria-live="polite" className="text-sm font-semibold text-indigo-800">
          {t("attempt.questionProgress", { current: questionIndex + 1, count: questions.length })}
        </p>
        <fieldset className="mt-4">
          <legend className="text-xl font-semibold">{currentQuestion.questionText}</legend>
          <div className="mt-5 space-y-3">
            {currentQuestion.options.map((option, index) => (
              <label
                className={`flex cursor-pointer items-start gap-3 rounded-lg border p-4 focus-within:outline focus-within:outline-2 focus-within:outline-indigo-700 ${
                  currentAnswer === index ? "border-indigo-700 bg-indigo-50" : "border-slate-300"
                }`}
                key={`${currentQuestion.questionId}-${index}`}
              >
                <input
                  checked={currentAnswer === index}
                  className="mt-1 accent-indigo-700"
                  name={`question-${currentQuestion.questionId}`}
                  onChange={() => setAnswers((current) => ({ ...current, [currentQuestion.questionId]: index }))}
                  type="radio"
                  value={index}
                />
                <span>{option}</span>
              </label>
            ))}
          </div>
        </fieldset>
        {submitMutation.isError && <p className="mt-4 text-sm text-red-700" role="alert">{t("attempt.submitFailed")}</p>}
        <div className="mt-6 flex flex-wrap justify-between gap-3">
          <button
            className={buttonClass}
            disabled={questionIndex === 0 || submitMutation.isPending}
            onClick={() => setQuestionIndex((index) => Math.max(index - 1, 0))}
            type="button"
          >
            {t("attempt.previous")}
          </button>
          {questionIndex < questions.length - 1 ? (
            <button
              className={primaryButtonClass}
              disabled={currentAnswer === undefined || submitMutation.isPending}
              onClick={() => setQuestionIndex((index) => Math.min(index + 1, questions.length - 1))}
              type="button"
            >
              {t("attempt.next")}
            </button>
          ) : (
            <button
              className={primaryButtonClass}
              disabled={!hasAllAnswers || submitMutation.isPending}
              onClick={() => submitMutation.mutate()}
              type="button"
            >
              {submitMutation.isPending ? t("attempt.submitting") : t("attempt.submit")}
            </button>
          )}
        </div>
        {!hasAllAnswers && questionIndex === questions.length - 1 && (
          <p className="mt-3 text-sm text-slate-600">{t("attempt.answerRequired")}</p>
        )}
      </div>
    </section>
  );
}

function attemptsMayContinue(
  assignmentId: string | null,
  catalog: { quizId: string; assignmentId: string | null; attemptsRemaining: number | null }[] | undefined,
  quizId: string,
): boolean {
  if (!assignmentId) return true;
  const quiz = catalog?.find((item) => item.quizId === quizId && item.assignmentId === assignmentId);
  return quiz?.attemptsRemaining === null || (quiz?.attemptsRemaining !== undefined && quiz.attemptsRemaining > 0);
}
