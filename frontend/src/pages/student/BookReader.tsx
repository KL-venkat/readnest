import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getBookEditions, getBookPage } from "../../api/bookApi";
import {
  endReadingSession,
  endReadingSessionKeepalive,
  getReadingProgress,
  lookupDictionary,
  sendReadingHeartbeat,
  startReadingSession,
} from "../../api/studentApi";
import { getStudentQuizForBook, getStudentQuizzes } from "../../api/quizApi";
import { useAuth } from "../../auth/AuthContext";
import { useBadgeToast } from "../../components/BadgeToast";
import { PageState } from "../../components/PageState";
import type { BookPage, BookSummary, ReadingSession } from "../../types/api";

type ReaderTheme = "light" | "dark" | "sepia";
type ReaderPreferences = { fontSize: number; dyslexiaFont: boolean; theme: ReaderTheme };
type LocalProgress = { lastPage: number; pending: boolean };
type DictionaryState =
  | { status: "closed" }
  | { status: "loading"; word: string }
  | { status: "ready"; word: string; definition: string }
  | { status: "error"; word: string };

const PREFERENCES_KEY = "readnest.reader.preferences";
const PENDING_ENDS_KEY = "readnest.reader.pending-session-ends";

function progressKey(bookId: string, editionId: string): string {
  return `readnest.reader.progress.${bookId}.${editionId}`;
}

function readProgress(bookId: string, editionId: string): LocalProgress | null {
  const raw = localStorage.getItem(progressKey(bookId, editionId));
  if (!raw) return null;
  try {
    const saved: unknown = JSON.parse(raw);
    if (
      typeof saved === "object" &&
      saved !== null &&
      "lastPage" in saved &&
      typeof saved.lastPage === "number" &&
      "pending" in saved &&
      typeof saved.pending === "boolean"
    ) return { lastPage: saved.lastPage, pending: saved.pending };
  } catch {
    return null;
  }
  return null;
}

function readPreferences(): ReaderPreferences {
  const raw = localStorage.getItem(PREFERENCES_KEY);
  if (!raw) return { fontSize: 20, dyslexiaFont: false, theme: "light" };
  try {
    const saved: unknown = JSON.parse(raw);
    if (typeof saved === "object" && saved !== null) {
      const prefs = saved as Partial<ReaderPreferences>;
      return {
        fontSize: typeof prefs.fontSize === "number" && prefs.fontSize >= 16 && prefs.fontSize <= 32 ? prefs.fontSize : 20,
        dyslexiaFont: prefs.dyslexiaFont === true,
        theme: prefs.theme === "dark" || prefs.theme === "sepia" ? prefs.theme : "light",
      };
    }
  } catch {
    return { fontSize: 20, dyslexiaFont: false, theme: "light" };
  }
  return { fontSize: 20, dyslexiaFont: false, theme: "light" };
}

function readPendingEnds(): string[] {
  const raw = localStorage.getItem(PENDING_ENDS_KEY);
  if (!raw) return [];
  try {
    const saved: unknown = JSON.parse(raw);
    return Array.isArray(saved) && saved.every((value) => typeof value === "string") ? saved : [];
  } catch {
    return [];
  }
}

function storeProgress(bookId: string, editionId: string, progress: LocalProgress): boolean {
  try {
    localStorage.setItem(progressKey(bookId, editionId), JSON.stringify(progress));
    return true;
  } catch {
    return false;
  }
}

function storePendingEnds(sessionIds: string[]): boolean {
  try {
    localStorage.setItem(PENDING_ENDS_KEY, JSON.stringify([...new Set(sessionIds)]));
    return true;
  } catch {
    return false;
  }
}

function stripWord(token: string): { before: string; word: string; after: string } | null {
  const match = token.match(/^([^\p{L}\p{M}\p{N}]*)([\p{L}\p{M}\p{N}]+(?:['’\-][\p{L}\p{M}\p{N}]+)*)([^\p{L}\p{M}\p{N}]*)$/u);
  return match ? { before: match[1], word: match[2], after: match[3] } : null;
}

export default function BookReader() {
  const { bookId } = useParams<{ bookId: string }>();
  const { t, i18n } = useTranslation("reader");
  const { session: authSession } = useAuth();
  const showBadges = useBadgeToast();
  const [searchParams, setSearchParams] = useSearchParams();
  const editionIdParam = searchParams.get("edition");
  const pageParam = Number.parseInt(searchParams.get("page") ?? "", 10);
  const [currentPage, setCurrentPage] = useState(Number.isFinite(pageParam) && pageParam > 0 ? pageParam : 1);
  const [readingSession, setReadingSession] = useState<ReadingSession | null>(null);
  const [startError, setStartError] = useState(false);
  const [progressStatus, setProgressStatus] = useState<"saved" | "queued" | null>(null);
  const [storageError, setStorageError] = useState(false);
  const [endingError, setEndingError] = useState(false);
  const [preferences, setPreferences] = useState<ReaderPreferences>(readPreferences);
  const [dictionary, setDictionary] = useState<DictionaryState>({ status: "closed" });
  const [playbackSpeed, setPlaybackSpeed] = useState(1);
  const [startAttempt, setStartAttempt] = useState(0);
  const audioRef = useRef<HTMLAudioElement>(null);
  const heartbeatQueue = useRef<Promise<void>>(Promise.resolve());
  const startRequests = useRef(new Map<string, Promise<ReadingSession>>());
  const currentSessionKey = useRef<string | null>(null);
  const initializedEdition = useRef<string | null>(null);
  const endedSessionIds = useRef(new Set<string>());
  const tokenRef = useRef(authSession?.accessToken ?? "");
  const languageRef = useRef(i18n.language);
  tokenRef.current = authSession?.accessToken ?? "";
  languageRef.current = i18n.language;

  const editionsQuery = useQuery({
    queryKey: ["book-editions", bookId],
    queryFn: () => getBookEditions(bookId!),
    enabled: Boolean(bookId),
  });
  const editions = editionsQuery.data ?? [];
  const selectedEdition = useMemo<BookSummary | undefined>(() => {
    if (editionIdParam) {
      const selected = editions.find((edition) => edition.editionId === editionIdParam);
      if (selected) return selected;
    }
    return editions.find((edition) => edition.languageCode === i18n.language.split("-")[0]) ?? editions[0];
  }, [editionIdParam, editions, i18n.language]);
  const progressQuery = useQuery({
    queryKey: ["reading-progress", bookId],
    queryFn: () => getReadingProgress(bookId!),
    enabled: Boolean(bookId),
    retry: 1,
  });
  const pageCount = selectedEdition?.pageCount ?? 0;
  const boundedPage = pageCount > 0 ? Math.min(currentPage, pageCount) : currentPage;
  const assignmentId = searchParams.get("assignmentId");
  const pageQuery = useQuery({
    queryKey: ["book-page", bookId, selectedEdition?.editionId, boundedPage],
    queryFn: () => getBookPage(bookId!, selectedEdition!.editionId, boundedPage),
    enabled: Boolean(bookId && selectedEdition && pageCount > 0),
    staleTime: 5 * 60 * 1000,
  });
  const quizCatalogQuery = useQuery({
    queryKey: ["student-quizzes", i18n.language],
    queryFn: getStudentQuizzes,
    enabled: Boolean(bookId && selectedEdition && pageCount > 0 && boundedPage >= pageCount && !assignmentId),
  });
  const assignedQuizQuery = useQuery({
    queryKey: ["student-book-quiz", bookId, assignmentId, i18n.language],
    queryFn: () => getStudentQuizForBook(bookId!, assignmentId),
    enabled: Boolean(bookId && selectedEdition && pageCount > 0 && boundedPage >= pageCount && assignmentId),
  });
  const bookQuiz = assignmentId
    ? assignedQuizQuery.data
    : quizCatalogQuery.data?.find((quiz) => quiz.bookId === bookId);
  const activeSession = readingSession?.editionId === selectedEdition?.editionId ? readingSession : null;

  const persistPage = useCallback((page: number, pending: boolean) => {
    if (!bookId || !selectedEdition) return;
    if (!storeProgress(bookId, selectedEdition.editionId, { lastPage: page, pending })) {
      setStorageError(true);
    }
  }, [bookId, selectedEdition]);

  const sendHeartbeat = useCallback((page: number) => {
    const sessionId = activeSession?.sessionId;
    if (!sessionId || !bookId || !selectedEdition) return;
    heartbeatQueue.current = heartbeatQueue.current
      .catch(() => undefined)
      .then(async () => {
        const latest = readProgress(bookId, selectedEdition.editionId);
        if (latest && latest.lastPage !== page) return;
        try {
          const heartbeat = await sendReadingHeartbeat(sessionId, { currentPage: page });
          showBadges(heartbeat.newlyEarnedBadgeCodes);
          const current = readProgress(bookId, selectedEdition.editionId);
          if (current?.lastPage === page) {
            persistPage(page, false);
            setProgressStatus("saved");
          }
        } catch {
          setProgressStatus("queued");
        }
      });
  }, [activeSession?.sessionId, bookId, persistPage, selectedEdition, showBadges]);

  useEffect(() => {
    if (!selectedEdition || !bookId) return;
    const stored = readProgress(bookId, selectedEdition.editionId);
    const urlPage = Number.parseInt(searchParams.get("page") ?? "", 10);
    const preferredPage = urlPage > 0
      ? urlPage
      : stored?.lastPage ?? (progressQuery.data?.lastPage || 1);
    const nextPage = Math.max(1, Math.min(preferredPage, selectedEdition.pageCount));
    if (initializedEdition.current !== selectedEdition.editionId) {
      initializedEdition.current = selectedEdition.editionId;
      setCurrentPage(nextPage);
      persistPage(nextPage, stored?.pending ?? true);
      setProgressStatus(stored?.pending ? "queued" : null);
      const nextParams = new URLSearchParams(searchParams);
      nextParams.set("edition", selectedEdition.editionId);
      nextParams.set("page", String(nextPage));
      if (nextParams.toString() !== searchParams.toString()) setSearchParams(nextParams, { replace: true });
    } else if (urlPage > 0 && urlPage !== currentPage) {
      setCurrentPage(nextPage);
    } else if (!urlPage && currentPage === 1 && !stored && progressQuery.data?.lastPage) {
      setCurrentPage(nextPage);
      persistPage(nextPage, true);
    }
  }, [bookId, currentPage, persistPage, progressQuery.data?.lastPage, searchParams, selectedEdition, setSearchParams]);

  useEffect(() => {
    if (!selectedEdition || !bookId) return;
    const key = `${bookId}:${selectedEdition.editionId}`;
    currentSessionKey.current = key;
    let request = startRequests.current.get(key);
    if (!request) {
      request = startReadingSession({
        editionId: selectedEdition.editionId,
        timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC",
      });
      startRequests.current.set(key, request);
    }
    request
      .then((started) => {
        if (currentSessionKey.current === key) {
          setReadingSession(started);
          setStartError(false);
        } else {
          void endReadingSessionKeepalive(started.sessionId, tokenRef.current, languageRef.current)
            .catch(() => {
              const pending = readPendingEnds();
              storePendingEnds([...pending, started.sessionId]);
            });
        }
      })
      .catch(() => {
        if (currentSessionKey.current === key) setStartError(true);
        startRequests.current.delete(key);
      });
    return () => {
      if (currentSessionKey.current === key) currentSessionKey.current = null;
    };
  }, [bookId, selectedEdition?.editionId, startAttempt]);

  useEffect(() => {
    if (!activeSession || !selectedEdition || !bookId) return;
    const syncCurrentPage = () => {
      const latest = readProgress(bookId, selectedEdition.editionId);
      sendHeartbeat(latest?.lastPage ?? currentPage);
    };
    syncCurrentPage();
    const timer = window.setInterval(syncCurrentPage, 30_000);
    window.addEventListener("online", syncCurrentPage);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener("online", syncCurrentPage);
    };
  }, [activeSession?.sessionId, bookId, currentPage, selectedEdition, sendHeartbeat]);

  useEffect(() => {
    if (!activeSession) return;
    const finishSession = () => {
      const id = activeSession.sessionId;
      if (endedSessionIds.current.has(id)) return;
      endedSessionIds.current.add(id);
      startRequests.current.delete(`${bookId}:${activeSession.editionId}`);
      const pending = readPendingEnds();
      if (!storePendingEnds([...pending, id])) setStorageError(true);
      void endReadingSessionKeepalive(id, tokenRef.current, languageRef.current)
        .then(() => {
          storePendingEnds(readPendingEnds().filter((pendingId) => pendingId !== id));
          setEndingError(false);
        })
        .catch(() => setEndingError(true));
    };
    window.addEventListener("pagehide", finishSession);
    return () => {
      window.removeEventListener("pagehide", finishSession);
      finishSession();
    };
  }, [activeSession?.sessionId]);

  useEffect(() => {
    const flushPendingEnds = async () => {
      let failed = false;
      for (const id of readPendingEnds()) {
        try {
          await endReadingSession(id);
          storePendingEnds(readPendingEnds().filter((pendingId) => pendingId !== id));
        } catch {
          failed = true;
          break;
        }
      }
      setEndingError(failed);
    };
    void flushPendingEnds();
    window.addEventListener("online", flushPendingEnds);
    return () => window.removeEventListener("online", flushPendingEnds);
  }, [authSession?.accessToken]);

  useEffect(() => {
    try {
      localStorage.setItem(PREFERENCES_KEY, JSON.stringify(preferences));
    } catch {
      setStorageError(true);
    }
  }, [preferences]);

  useEffect(() => {
    if (!startError) return;
    const retry = () => setStartAttempt((attempt) => attempt + 1);
    window.addEventListener("online", retry);
    return () => window.removeEventListener("online", retry);
  }, [startError]);

  useEffect(() => {
    const rtl = pageQuery.data?.direction === "RTL";
    function handleKeyDown(event: KeyboardEvent) {
      const target = event.target;
      if (target instanceof HTMLElement && target.closest("input, textarea, select, [contenteditable='true']")) return;
      if (event.key === "ArrowRight") {
        event.preventDefault();
        changePage(rtl ? boundedPage - 1 : boundedPage + 1);
      } else if (event.key === "ArrowLeft") {
        event.preventDefault();
        changePage(rtl ? boundedPage + 1 : boundedPage - 1);
      }
    }
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  });

  useEffect(() => {
    if (audioRef.current) audioRef.current.playbackRate = playbackSpeed;
  }, [pageQuery.data?.audioUrl, playbackSpeed]);

  function changePage(requestedPage: number) {
    if (!selectedEdition || pageCount < 1) return;
    const nextPage = Math.max(1, Math.min(requestedPage, pageCount));
    if (nextPage === currentPage) return;
    setCurrentPage(nextPage);
    persistPage(nextPage, true);
    setProgressStatus("queued");
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set("edition", selectedEdition.editionId);
    nextParams.set("page", String(nextPage));
    setSearchParams(nextParams, { replace: true });
    sendHeartbeat(nextPage);
  }

  function changeTheme(theme: ReaderTheme) {
    setPreferences((current) => ({ ...current, theme }));
  }

  function setFontSize(fontSize: number) {
    setPreferences((current) => ({ ...current, fontSize: Math.max(16, Math.min(32, fontSize)) }));
  }

  async function showDefinition(word: string, page: BookPage) {
    setDictionary({ status: "loading", word });
    try {
      const entry = await lookupDictionary(word, page.languageCode);
      setDictionary({ status: "ready", word, definition: entry.definition });
    } catch {
      setDictionary({ status: "error", word });
    }
  }

  function renderPageText(page: BookPage) {
    return page.textContent.split(/(\s+)/u).map((token, index) => {
      const parts = stripWord(token);
      if (!parts) return <span key={index}>{token}</span>;
      return (
        <span key={index}>
          {parts.before}
          <button
            aria-label={t("lookupWord", { word: parts.word })}
            className="rounded-sm underline decoration-dotted underline-offset-4 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
            onClick={() => void showDefinition(parts.word, page)}
            type="button"
          >
            {parts.word}
          </button>
          {parts.after}
        </span>
      );
    });
  }

  function handleTouchStart(event: React.TouchEvent<HTMLElement>) {
    (event.currentTarget as HTMLElement & { startX?: number }).startX = event.changedTouches[0]?.screenX;
  }

  function handleTouchEnd(event: React.TouchEvent<HTMLElement>) {
    const element = event.currentTarget as HTMLElement & { startX?: number };
    const startX = element.startX;
    const endX = event.changedTouches[0]?.screenX;
    if (startX === undefined || endX === undefined || Math.abs(endX - startX) < 50) return;
    const rtl = pageQuery.data?.direction === "RTL";
    const swipeNext = rtl ? endX > startX : endX < startX;
    changePage(boundedPage + (swipeNext ? 1 : -1));
  }

  if (editionsQuery.isPending) return <PageState kind="loading" />;
  if (editionsQuery.isError) return <PageState kind="error" onRetry={() => void editionsQuery.refetch()} />;
  if (!selectedEdition) return <PageState kind="empty" />;

  const page = pageQuery.data;
  const themeClasses = preferences.theme === "dark"
    ? "border-slate-700 bg-slate-900 text-slate-100"
    : preferences.theme === "sepia"
      ? "border-amber-200 bg-amber-50 text-amber-950"
      : "border-slate-200 bg-white text-slate-900";
  const lang = page?.languageCode ?? selectedEdition.languageCode;
  const direction = page?.direction === "RTL" ? "rtl" : "ltr";

  return (
    <article>
      <header className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link className="font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" to={`/books/${bookId}`}>
            {t("back")}
          </Link>
          <h1 className="mt-3 text-2xl font-bold">{selectedEdition.title}</h1>
        </div>
        <label className="flex items-center gap-2 text-sm font-medium" htmlFor="reader-edition">
          <span>{t("language")}</span>
          <select
            className="rounded-md border border-slate-300 bg-white px-3 py-2 text-start text-slate-900 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
            id="reader-edition"
            value={selectedEdition.editionId}
            onChange={(event) => {
              const next = new URLSearchParams(searchParams);
              next.set("edition", event.target.value);
              next.set("page", String(currentPage));
              setSearchParams(next);
            }}
          >
            {editions.map((edition) => (
              <option key={edition.editionId} value={edition.editionId}>
                {edition.availableLanguages.find(({ code }) => code === edition.languageCode)?.nameNative ?? edition.languageCode}
              </option>
            ))}
          </select>
        </label>
      </header>

      <section className="mb-5 rounded-xl border border-slate-200 bg-white p-4" aria-label={t("readerControls")}>
        <div className="flex flex-wrap items-end gap-4">
          <div className="flex items-center gap-2">
            <button
              aria-label={t("decreaseFont")}
              className="rounded-md border border-slate-300 px-3 py-2 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
              onClick={() => setFontSize(preferences.fontSize - 2)}
              type="button"
            >{t("decreaseFontSymbol")}</button>
            <label className="flex flex-col gap-1 text-sm font-medium" htmlFor="reader-font-size">
              <span>{t("fontSize")}</span>
              <input
                className="accent-indigo-700"
                id="reader-font-size"
                max={32}
                min={16}
                onChange={(event) => setFontSize(Number(event.target.value))}
                type="range"
                value={preferences.fontSize}
              />
            </label>
            <button
              aria-label={t("increaseFont")}
              className="rounded-md border border-slate-300 px-3 py-2 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
              onClick={() => setFontSize(preferences.fontSize + 2)}
              type="button"
            >{t("increaseFontSymbol")}</button>
          </div>
          <label className="flex items-center gap-2 text-sm font-medium">
            <input
              checked={preferences.dyslexiaFont}
              onChange={(event) => setPreferences((current) => ({ ...current, dyslexiaFont: event.target.checked }))}
              type="checkbox"
            />
            {t("dyslexiaFont")}
          </label>
          <label className="flex flex-col gap-1 text-sm font-medium" htmlFor="reader-theme">
            <span>{t("theme")}</span>
            <select
              className="rounded-md border border-slate-300 bg-white px-3 py-2 text-start text-slate-900 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
              id="reader-theme"
              onChange={(event) => changeTheme(event.target.value as ReaderTheme)}
              value={preferences.theme}
            >
              <option value="light">{t("themes.light")}</option>
              <option value="dark">{t("themes.dark")}</option>
              <option value="sepia">{t("themes.sepia")}</option>
            </select>
          </label>
          {page?.audioUrl && (
            <div className="flex min-w-56 flex-1 flex-col gap-2">
              <span className="text-sm font-medium">{t("audio")}</span>
              <audio aria-label={t("audio")} className="w-full" controls key={page.audioUrl} ref={audioRef} src={page.audioUrl}>
                {t("audioUnsupported")}
              </audio>
              <label className="flex items-center gap-2 text-sm" htmlFor="audio-speed">
                <span>{t("playbackSpeed")}</span>
                <select
                  className="rounded-md border border-slate-300 px-2 py-1 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                  id="audio-speed"
                  onChange={(event) => setPlaybackSpeed(Number(event.target.value))}
                  value={playbackSpeed}
                >
                  <option value={0.75}>{t("speed", { speed: 0.75 })}</option>
                  <option value={1}>{t("speed", { speed: 1 })}</option>
                  <option value={1.25}>{t("speed", { speed: 1.25 })}</option>
                  <option value={1.5}>{t("speed", { speed: 1.5 })}</option>
                </select>
              </label>
            </div>
          )}
        </div>
      </section>

      <div className="mb-3 flex items-center justify-between gap-3">
        <span aria-live="polite" className="text-sm font-medium">{t("pageOf", { page: boundedPage, count: pageCount })}</span>
        {progressStatus && <span className="text-sm text-slate-600" role="status">{t(`progress${progressStatus === "saved" ? "Saved" : "Queued"}`)}</span>}
      </div>
      <div
        aria-valuemax={pageCount}
        aria-valuemin={1}
        aria-valuenow={boundedPage}
        className="mb-6 h-2 overflow-hidden rounded-full bg-slate-200"
        role="progressbar"
        aria-label={t("progress")}
      >
        <div className="h-full bg-indigo-700 transition-[width]" style={{ width: `${Math.min(100, (boundedPage / Math.max(1, pageCount)) * 100)}%` }} />
      </div>

      {pageQuery.isPending && <PageState kind="loading" />}
      {pageQuery.isError && <PageState kind="error" onRetry={() => void pageQuery.refetch()} />}
      {page && (
        <section
          className={`min-h-[22rem] rounded-2xl border p-6 shadow-sm sm:p-10 ${themeClasses}`}
          dir={direction}
          lang={lang}
          onTouchEnd={handleTouchEnd}
          onTouchStart={handleTouchStart}
          aria-label={t("readerPage")}
        >
          {page.imageUrl && <img alt={t("illustration")} className="mx-auto mb-8 max-h-80 max-w-full rounded-lg object-contain" src={page.imageUrl} />}
          <div className={`mx-auto max-w-3xl whitespace-pre-wrap leading-relaxed ${preferences.dyslexiaFont ? "font-dyslexia tracking-wide [word-spacing:0.12em]" : ""}`} style={{ fontSize: `${preferences.fontSize}px` }}>
            {renderPageText(page)}
          </div>
        </section>
      )}

      {page && boundedPage >= pageCount && bookQuiz && (
        <section className="mt-6 rounded-xl border border-indigo-200 bg-indigo-50 p-5" aria-labelledby="reader-quiz-heading">
          <h2 className="text-xl font-semibold" id="reader-quiz-heading">{t("quizPromptTitle")}</h2>
          <Link
            className="mt-3 inline-flex rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700"
            to={`/quiz/${bookQuiz.quizId}${bookQuiz.assignmentId ? `?assignmentId=${encodeURIComponent(bookQuiz.assignmentId)}` : ""}`}
          >
            {t("takeQuiz")}
          </Link>
        </section>
      )}
      {page && boundedPage >= pageCount && (quizCatalogQuery.isError || assignedQuizQuery.isError) && (
        <p className="mt-4 text-sm text-red-700" role="alert">{t("quizLoadFailed")}</p>
      )}

      {dictionary.status !== "closed" && (
        <aside
          aria-label={t("dictionary")}
          className="fixed bottom-4 end-4 z-10 max-w-sm rounded-xl border border-slate-300 bg-white p-5 text-slate-900 shadow-xl"
          role="dialog"
        >
          <div className="flex items-start justify-between gap-4">
            <h2 className="font-semibold">{t("dictionaryWord", { word: dictionary.word })}</h2>
            <button
              aria-label={t("closeDictionary")}
              className="rounded-md px-2 py-1 text-lg focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
              onClick={() => setDictionary({ status: "closed" })}
              type="button"
            >{t("closeDictionary")}</button>
          </div>
          <p aria-live="polite" className="mt-2 text-sm leading-6">
            {dictionary.status === "loading" ? t("dictionaryLoading") : dictionary.status === "error" ? t("dictionaryUnavailable") : dictionary.definition}
          </p>
        </aside>
      )}

      <nav className="mt-6 flex items-center justify-between gap-4" aria-label={t("pageNavigation")}>
        <button
          className="rounded-md border border-slate-300 px-4 py-2 font-medium hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700 disabled:opacity-50"
          disabled={boundedPage <= 1}
          onClick={() => changePage(boundedPage - 1)}
          type="button"
        >{t("previousPage")}</button>
        <button
          className="rounded-md bg-indigo-700 px-4 py-2 font-medium text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50"
          disabled={boundedPage >= pageCount}
          onClick={() => changePage(boundedPage + 1)}
          type="button"
        >{t("nextPage")}</button>
      </nav>

      {(storageError || startError || endingError || progressQuery.isError) && (
        <div className="mt-4 space-y-2 text-sm text-amber-900" role="status">
          {storageError && <p>{t("storageError")}</p>}
          {startError && <p>{t("sessionStartError")}</p>}
          {endingError && <p>{t("sessionEndQueued")}</p>}
          {progressQuery.isError && <p>{t("progressLoadError")}</p>}
        </div>
      )}
    </article>
  );
}
