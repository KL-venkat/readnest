import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import { AuthContext, type AuthContextValue } from "../auth/AuthContext";
import { LibraryFilters } from "../components/LibraryFilters";
import BookReader from "../pages/student/BookReader";
import { getBookEditions, getBookPage } from "../api/bookApi";
import {
  endReadingSession,
  endReadingSessionKeepalive,
  getReadingProgress,
  sendReadingHeartbeat,
  startReadingSession,
} from "../api/studentApi";
import i18n from "../i18n";
import type { BookFilters, BookPage, BookSummary, ReadingSession } from "../types/api";

vi.mock("../api/bookApi", () => ({
  getBookEditions: vi.fn(),
  getBookPage: vi.fn(),
}));

vi.mock("../api/studentApi", () => ({
  endReadingSession: vi.fn(),
  endReadingSessionKeepalive: vi.fn(),
  getReadingProgress: vi.fn(),
  lookupDictionary: vi.fn(),
  sendReadingHeartbeat: vi.fn(),
  startReadingSession: vi.fn(),
}));

vi.mock("../api/quizApi", () => ({
  getStudentQuizzes: vi.fn(),
}));

vi.mock("../components/BadgeToast", () => ({
  useBadgeToast: () => vi.fn(),
}));

const enBook: BookSummary = {
  bookId: "book-1",
  editionId: "edition-en",
  languageCode: "en",
  title: "The Story",
  description: "A short story",
  coverUrl: null,
  readingLevel: "Beginner",
  pageCount: 2,
  license: "CC BY",
  sourceUrl: "https://example.test/story",
  availableLanguages: [
    { code: "en", nameNative: "English", direction: "LTR" },
    { code: "hi", nameNative: "हिन्दी", direction: "LTR" },
    { code: "ar", nameNative: "العربية", direction: "RTL" },
  ],
  genres: [],
};
const hiBook: BookSummary = { ...enBook, editionId: "edition-hi", languageCode: "hi", title: "कहानी" };
const arBook: BookSummary = { ...enBook, editionId: "edition-ar", languageCode: "ar", title: "قصة" };
const filters: BookFilters = {
  languages: [
    { code: "en", nameNative: "English", direction: "LTR" },
    { code: "fr", nameNative: "Français", direction: "LTR" },
  ],
  readingLevels: ["Beginner", "Intermediate"],
  genres: [{ code: "fantasy", name: "Fantasy" }],
};

const page = (editionId: string, pageNumber: number, languageCode: "en" | "hi" | "ar"): BookPage => ({
  bookId: "book-1",
  editionId,
  languageCode,
  direction: languageCode === "ar" ? "RTL" : "LTR",
  pageNumber,
  pageCount: 2,
  textContent: `${languageCode === "hi" ? "कहानी" : languageCode === "ar" ? "قصة" : pageNumber === 1 ? "First" : "Second"} page`,
  imageUrl: null,
  audioUrl: null,
});

const readingSession: ReadingSession = {
  sessionId: "session-1",
  bookId: "book-1",
  editionId: "edition-en",
  lastPage: 0,
  pageCount: 2,
  status: "IN_PROGRESS",
  newlyEarnedBadgeCodes: [],
};

const authValue: AuthContextValue = {
  session: null,
  loading: false,
  authError: null,
  login: vi.fn().mockResolvedValue(undefined),
  register: vi.fn().mockResolvedValue(undefined),
  logout: vi.fn().mockResolvedValue(undefined),
  updatePreferredLanguage: vi.fn().mockResolvedValue(undefined),
  clearAuthError: vi.fn(),
};

function LocationOutput() {
  const location = useLocation();
  return <output data-testid="location-search">{location.search}</output>;
}

function renderReader(initialEntry = "/reader/book-1?edition=edition-en&page=1") {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthContext.Provider value={authValue}>
        <MemoryRouter initialEntries={[initialEntry]}>
          <Routes>
            <Route path="/reader/:bookId" element={<BookReader />} />
          </Routes>
          <LocationOutput />
        </MemoryRouter>
      </AuthContext.Provider>
    </QueryClientProvider>,
  );
}

beforeEach(async () => {
  localStorage.clear();
  vi.clearAllMocks();
  await i18n.changeLanguage("en");
  await i18n.loadNamespaces(["library", "reader"]);
  const { getStudentQuizzes } = await import("../api/quizApi");
  vi.mocked(getStudentQuizzes).mockResolvedValue([]);
  vi.mocked(getBookEditions).mockResolvedValue([enBook, hiBook, arBook]);
  vi.mocked(getBookPage).mockImplementation(async (_bookId, editionId, pageNumber) =>
    page(editionId, pageNumber, editionId === "edition-hi" ? "hi" : editionId === "edition-ar" ? "ar" : "en"));
  vi.mocked(getReadingProgress).mockResolvedValue({
    bookId: "book-1",
    lastPage: 1,
    pageCount: 2,
    status: "IN_PROGRESS",
    updatedAt: null,
  });
  vi.mocked(startReadingSession).mockImplementation(async ({ editionId }) => ({
    ...readingSession,
    sessionId: `session-${editionId}`,
    editionId,
  }));
  vi.mocked(sendReadingHeartbeat).mockResolvedValue(readingSession);
  vi.mocked(endReadingSession).mockResolvedValue(undefined);
  vi.mocked(endReadingSessionKeepalive).mockResolvedValue(undefined);
});

afterEach(() => {
  cleanup();
});

describe("library filters", () => {
  it("keeps selected filters and debounced search in the URL", async () => {
    render(
      <MemoryRouter initialEntries={["/library?lang=fr&level=Beginner"]}>
        <Routes>
          <Route path="/library" element={<LibraryFilters filters={filters} />} />
        </Routes>
        <LocationOutput />
      </MemoryRouter>,
    );

    fireEvent.change(screen.getByRole("combobox", { name: i18n.t("library:filters.genre") }), {
      target: { value: "fantasy" },
    });
    expect(screen.getByTestId("location-search").textContent).toContain("genre=fantasy");

    fireEvent.change(screen.getByRole("searchbox", { name: i18n.t("library:searchLabel") }), {
      target: { value: "Moon story" },
    });
    await waitFor(() => expect(screen.getByTestId("location-search").textContent).toContain("q=Moon+story"));
    expect(screen.getByTestId("location-search").textContent).toContain("lang=fr");
    expect(screen.getByTestId("location-search").textContent).toContain("level=Beginner");
  });
});

describe("reader navigation", () => {
  it("loads the next page using the next-page control", async () => {
    renderReader();
    const next = await screen.findByRole("button", { name: i18n.t("reader:nextPage") });
    await screen.findByRole("button", { name: i18n.t("reader:lookupWord", { word: "First" }) });

    fireEvent.click(next);

    await screen.findByRole("button", { name: i18n.t("reader:lookupWord", { word: "Second" }) });
    await waitFor(() => expect(getBookPage).toHaveBeenCalledWith("book-1", "edition-en", 2));
    expect(screen.getByTestId("location-search").textContent).toContain("page=2");
  });

  it("supports arrow-key page navigation", async () => {
    renderReader();
    await screen.findByRole("button", { name: i18n.t("reader:lookupWord", { word: "First" }) });

    fireEvent.keyDown(window, { key: "ArrowRight" });

    await screen.findByRole("button", { name: i18n.t("reader:lookupWord", { word: "Second" }) });
    expect(screen.getByTestId("location-search").textContent).toContain("page=2");
  });

  it("keeps the current page when switching to another language edition", async () => {
    renderReader();
    fireEvent.click(await screen.findByRole("button", { name: i18n.t("reader:nextPage") }));
    await screen.findByRole("button", { name: i18n.t("reader:lookupWord", { word: "Second" }) });

    fireEvent.change(screen.getByRole("combobox", { name: i18n.t("reader:language") }), {
      target: { value: "edition-hi" },
    });

    await screen.findByRole("button", { name: i18n.t("reader:lookupWord", { word: "कहानी" }) });
    await waitFor(() => expect(getBookPage).toHaveBeenCalledWith("book-1", "edition-hi", 2));
    expect(screen.getByTestId("location-search").textContent).toContain("page=2");
  });

  it("uses the Arabic edition direction while the interface stays English", async () => {
    renderReader();
    fireEvent.change(await screen.findByRole("combobox", { name: i18n.t("reader:language") }), {
      target: { value: "edition-ar" },
    });

    await screen.findByRole("button", { name: i18n.t("reader:lookupWord", { word: "قصة" }) });
    expect(screen.getByRole("region", { name: i18n.t("reader:readerPage") }).getAttribute("dir")).toBe("rtl");
    expect(screen.getByRole("region", { name: i18n.t("reader:readerPage") }).getAttribute("lang")).toBe("ar");
    expect(document.documentElement.lang).toBe("en");
  });
});
