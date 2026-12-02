import { fireEvent, render, screen, waitFor, cleanup } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import {
  createClassAssignment,
  getClassAlerts,
  getClassQuizResults,
  getTeacherDashboard,
  getTeacherClass,
  getTeacherClasses,
} from "../api/teacherApi";
import { getBookEditions, getLibrary } from "../api/bookApi";
import TeacherClassDetail from "../pages/teacher/ClassDetail";
import TeacherAssignBook from "../pages/teacher/AssignBook";
import TeacherDashboard from "../pages/teacher/Dashboard";
import i18n from "../i18n";
import type { BookSummary, PageResponse, TeacherClassDetail as ClassDetailData } from "../types/api";

vi.mock("../api/teacherApi", () => ({
  addClassStudent: vi.fn(),
  archiveTeacherClass: vi.fn(),
  createClassAssignment: vi.fn(),
  createTeacherClass: vi.fn(),
  deleteClassAssignment: vi.fn(),
  getClassAlerts: vi.fn(),
  getClassQuizResults: vi.fn(),
  getClassProgressCsv: vi.fn(),
  getStudentProgress: vi.fn(),
  getTeacherDashboard: vi.fn(),
  getTeacherClass: vi.fn(),
  getTeacherClasses: vi.fn(),
  getTeacherQuizEditor: vi.fn(),
  regenerateJoinCode: vi.fn(),
  removeClassStudent: vi.fn(),
  updateClassAssignment: vi.fn(),
  updateTeacherClass: vi.fn(),
}));

vi.mock("../api/bookApi", () => ({
  getBookEditions: vi.fn(),
  getLibrary: vi.fn(),
}));

const book: BookSummary = {
  bookId: "book-1",
  editionId: "edition-en",
  languageCode: "en",
  title: "The Seed's Long Walk",
  description: "A story about a seed.",
  coverUrl: null,
  readingLevel: "Beginner",
  pageCount: 1,
  license: "CC0-1.0",
  sourceUrl: "/content/original/seed-long-walk",
  availableLanguages: [{ code: "en", nameNative: "English", direction: "LTR" }],
  genres: [],
};

const classroom = {
  id: "class-1",
  name: "Maple Readers",
  joinCode: "MAPLE123",
  createdAt: "2025-01-01T00:00:00Z",
  archivedAt: null,
  leaderboardEnabled: false,
  studentCount: 2,
  assignmentCount: 0,
};

const classDetail: ClassDetailData = {
  classroom,
  students: [
    {
      studentId: "student-1",
      displayName: "Asha Patel",
      email: "asha@example.test",
      joinedAt: "2025-01-01T00:00:00Z",
      lastActivityDate: "2025-01-05",
      readingLevel: "Beginner",
      secondsSpent: 240,
      completedAssignments: 2,
      totalAssignments: 2,
      status: "COMPLETED",
    },
    {
      studentId: "student-2",
      displayName: "Mateo Garcia",
      email: "mateo@example.test",
      joinedAt: "2025-01-02T00:00:00Z",
      lastActivityDate: null,
      readingLevel: "Unassessed",
      secondsSpent: 0,
      completedAssignments: 0,
      totalAssignments: 2,
      status: "NOT_STARTED",
    },
  ],
  assignments: [],
};

const libraryPage: PageResponse<BookSummary> = {
  content: [book],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
  first: true,
  last: true,
};

const dashboard = {
  classCount: 1,
  studentCount: 2,
  activeReadersThisWeek: 1,
  overdueAssignments: 1,
  completionByAssignment: [{
    assignmentId: "assignment-1",
    classId: classroom.id,
    className: classroom.name,
    bookTitle: book.title,
    dueDate: null,
    completedStudents: 1,
    totalStudents: 2,
    completionRate: 50,
  }],
  readingTimeTrend: [{
    date: "2025-01-05",
    seconds: 120,
  }],
  levelDistribution: [{ readingLevel: "Beginner", studentCount: 2 }],
  classes: [classroom],
};

function renderAt(path: string, page: React.ReactNode) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="/teacher" element={page} />
          <Route path="/teacher/classes/:classId" element={page} />
          <Route path="/teacher/classes/:classId/assign" element={page} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(async () => {
  vi.clearAllMocks();
  await i18n.changeLanguage("en");
  await i18n.loadNamespaces(["teacher", "library", "quiz"]);
  vi.mocked(getTeacherClass).mockResolvedValue(classDetail);
  vi.mocked(getTeacherClasses).mockResolvedValue([classroom]);
  vi.mocked(getTeacherDashboard).mockResolvedValue(dashboard);
  vi.mocked(getClassAlerts).mockResolvedValue([]);
  vi.mocked(getClassQuizResults).mockResolvedValue([]);
  vi.mocked(getLibrary).mockResolvedValue(libraryPage);
  vi.mocked(getBookEditions).mockResolvedValue([book]);
  vi.mocked(createClassAssignment).mockResolvedValue({
    assignmentId: "assignment-1",
    classId: classroom.id,
    book,
    dueDate: null,
    note: null,
    maxQuizAttempts: 3,
    completedStudents: 0,
    totalStudents: 2,
    completionRate: 0,
    studentIds: [],
  });
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("teacher assign book flow", () => {
  it("searches the library, chooses an edition, and assigns it to the whole class", async () => {
    renderAt("/teacher/classes/class-1/assign", <TeacherAssignBook />);

    fireEvent.click(await screen.findByRole("button", { name: /The Seed's Long Walk/ }));
    fireEvent.change(await screen.findByRole("combobox", { name: i18n.t("teacher:assign.editionLabel") }), {
      target: { value: "edition-en" },
    });
    fireEvent.click(screen.getByRole("button", { name: i18n.t("teacher:assign.save") }));

    await waitFor(() => expect(createClassAssignment).toHaveBeenCalledWith("class-1", {
      editionId: "edition-en",
      dueDate: null,
      note: null,
      studentIds: null,
      maxQuizAttempts: 3,
    }));
    expect(getLibrary).toHaveBeenCalledWith({
      lang: "en",
      q: undefined,
      page: 0,
      size: 20,
    });
  });
});

describe("class progress table", () => {
  it("filters roster rows by completion status", async () => {
    renderAt("/teacher/classes/class-1", <TeacherClassDetail />);
    expect(await screen.findByText("Asha Patel")).toBeTruthy();
    expect(screen.getByText("Mateo Garcia")).toBeTruthy();

    fireEvent.change(screen.getByRole("combobox", { name: i18n.t("teacher:classDetail.filterStatus") }), {
      target: { value: "COMPLETED" },
    });

    await waitFor(() => {
      expect(screen.getByText("Asha Patel")).toBeTruthy();
      expect(screen.queryByText("Mateo Garcia")).toBeNull();
    });
  });

});

describe("teacher dashboard charts", () => {
  it("places chart axes and content in RTL when Arabic is selected", async () => {
    vi.stubGlobal("ResizeObserver", class {
      observe() {}
      unobserve() {}
      disconnect() {}
    });
    await i18n.changeLanguage("ar");
    await i18n.loadNamespaces("teacher");
    renderAt("/teacher", <TeacherDashboard />);

    expect(await screen.findByText("لوحة معلومات المعلم")).toBeTruthy();
    expect(document.documentElement.getAttribute("dir")).toBe("rtl");
    expect(document.querySelectorAll('[dir="rtl"].h-72').length).toBe(3);
    expect(screen.getAllByRole("table").length).toBe(3);
  });
});
