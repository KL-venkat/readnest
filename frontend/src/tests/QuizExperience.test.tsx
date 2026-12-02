import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import {
  getStudentQuizAttempt,
  getStudentQuizzes,
  startStudentQuizAttempt,
  submitStudentQuizAttempt,
} from "../api/quizApi";
import {
  createTeacherQuiz,
  getTeacherClass,
  getTeacherQuizEditor,
} from "../api/teacherApi";
import i18n from "../i18n";
import StudentQuizPage from "../pages/student/Quiz";
import TeacherQuizBuilder from "../pages/teacher/QuizBuilder";
import type {
  ClassStudent,
  QuizEditor,
  StudentQuizAttempt,
  StudentQuizCatalogItem,
  TeacherClassDetail,
} from "../types/api";

vi.mock("../api/quizApi", () => ({
  getStudentQuizAttempt: vi.fn(),
  getStudentQuizzes: vi.fn(),
  startStudentQuizAttempt: vi.fn(),
  submitStudentQuizAttempt: vi.fn(),
}));

vi.mock("../api/teacherApi", () => ({
  createTeacherQuiz: vi.fn(),
  getTeacherClass: vi.fn(),
  getTeacherQuizEditor: vi.fn(),
  updateTeacherQuiz: vi.fn(),
}));

vi.mock("../components/BadgeToast", () => ({
  useBadgeToast: () => vi.fn(),
}));

const catalog: StudentQuizCatalogItem[] = [{
  quizId: "quiz-1",
  bookId: "book-1",
  bookTitle: "The Seed's Long Walk",
  languageUsed: "en",
  fellBackToEnglish: false,
  assignmentId: "assignment-1",
  questionCount: 2,
  attemptsRemaining: 3,
}];

const startedAttempt: StudentQuizAttempt = {
  attemptId: "attempt-1",
  quizId: "quiz-1",
  languageUsed: "en",
  completed: false,
  score: null,
  timeTakenSeconds: null,
  questions: [
    {
      questionId: "question-1",
      type: "MULTIPLE_CHOICE",
      questionText: "What does the seed need?",
      options: ["Water", "A bicycle"],
      sortOrder: 0,
    },
    {
      questionId: "question-2",
      type: "TRUE_FALSE",
      questionText: "A seed can grow into a plant.",
      options: ["True", "False"],
      sortOrder: 1,
    },
  ],
  results: [],
  newlyEarnedBadgeCodes: [],
};

const completedAttempt: StudentQuizAttempt = {
  ...startedAttempt,
  completed: true,
  score: 100,
  timeTakenSeconds: 35,
  results: startedAttempt.questions.map((question, index) => ({
    ...question,
    selectedOptionIndex: 0,
    correctOptionIndex: 0,
    correct: true,
    explanation: index === 0 ? "Seeds need water to begin growing." : "A seed can grow into a plant.",
  })),
};

const book = {
  bookId: "book-1",
  editionId: "edition-en",
  languageCode: "en" as const,
  title: "The Seed's Long Walk",
  description: "An original story.",
  coverUrl: null,
  readingLevel: "Beginner",
  pageCount: 4,
  license: "CC0-1.0",
  sourceUrl: "/content/original/seed-long-walk",
  availableLanguages: [{ code: "en", nameNative: "English", direction: "LTR" }],
  genres: [],
};

const student: ClassStudent = {
  studentId: "student-1",
  displayName: "Asha Reader",
  email: "asha@example.test",
  joinedAt: "2025-01-01T00:00:00Z",
  lastActivityDate: null,
  readingLevel: "Beginner",
  secondsSpent: 0,
  completedAssignments: 0,
  totalAssignments: 1,
  status: "NOT_STARTED",
};

const classDetail: TeacherClassDetail = {
  classroom: {
    id: "class-1",
    name: "Maple Readers",
    joinCode: "MAPLE123",
    createdAt: "2025-01-01T00:00:00Z",
    archivedAt: null,
    leaderboardEnabled: false,
    studentCount: 1,
    assignmentCount: 1,
  },
  students: [student],
  assignments: [{
    assignmentId: "assignment-1",
    classId: "class-1",
    book,
    dueDate: null,
    note: null,
    maxQuizAttempts: 3,
    completedStudents: 0,
    totalStudents: 1,
    completionRate: 0,
    studentIds: [],
  }],
};

const initialEditor: QuizEditor = {
  quizId: null,
  bookId: book.bookId,
  bookTitle: book.title,
  questions: [],
};

function renderWithRoute(path: string, route: string, page: React.ReactNode) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path={route} element={page} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(async () => {
  vi.clearAllMocks();
  await i18n.changeLanguage("en");
  await i18n.loadNamespaces(["quiz", "teacher"]);
  vi.mocked(getStudentQuizzes).mockResolvedValue(catalog);
  vi.mocked(startStudentQuizAttempt).mockResolvedValue(startedAttempt);
  vi.mocked(getStudentQuizAttempt).mockResolvedValue(startedAttempt);
  vi.mocked(submitStudentQuizAttempt).mockResolvedValue(completedAttempt);
  vi.mocked(getTeacherClass).mockResolvedValue(classDetail);
  vi.mocked(getTeacherQuizEditor).mockResolvedValue(initialEditor);
  vi.mocked(createTeacherQuiz).mockImplementation(async (_classId, request) => ({
    ...initialEditor,
    quizId: "quiz-created",
    questions: request.questions.map((question, index) => ({
      ...question,
      questionId: `question-${index + 1}`,
    })),
  }));
});

afterEach(() => cleanup());

describe("student quiz flow", () => {
  it("starts, navigates, submits answers, and reveals explanations after grading", async () => {
    renderWithRoute(
      "/quiz/quiz-1?assignmentId=assignment-1",
      "/quiz/:quizId",
      <StudentQuizPage />,
    );

    await screen.findByText("What does the seed need?");
    expect(startStudentQuizAttempt).toHaveBeenCalledWith("quiz-1", "assignment-1");
    expect(screen.queryByText(/Correct answer:/)).toBeNull();

    fireEvent.click(screen.getByRole("radio", { name: "Water" }));
    fireEvent.click(screen.getByRole("button", { name: i18n.t("quiz:attempt.next") }));
    fireEvent.click(await screen.findByRole("radio", { name: "True" }));
    fireEvent.click(screen.getByRole("button", { name: i18n.t("quiz:attempt.submit") }));

    expect(await screen.findByRole("heading", { name: i18n.t("quiz:results.title") })).toBeTruthy();
    expect(screen.getByText(/Seeds need water to begin growing\./)).toBeTruthy();
    expect(submitStudentQuizAttempt).toHaveBeenCalledWith("attempt-1", [
      { questionId: "question-1", selectedOptionIndex: 0 },
      { questionId: "question-2", selectedOptionIndex: 0 },
    ]);
  });
});

describe("teacher quiz builder", () => {
  it("saves English and Spanish translations for an assigned book", async () => {
    renderWithRoute(
      "/teacher/classes/class-1/quizzes",
      "/teacher/classes/:classId/quizzes",
      <TeacherQuizBuilder />,
    );

    await screen.findByText("The Seed's Long Walk", { selector: "p" });
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.questionText")), {
      target: { value: "What does the seed need?" },
    });
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.option", { number: 1 })), {
      target: { value: "Water" },
    });
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.option", { number: 2 })), {
      target: { value: "A bicycle" },
    });
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.explanation")), {
      target: { value: "Seeds need water to grow." },
    });

    fireEvent.click(screen.getByRole("tab", { name: "Español" }));
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.questionText")), {
      target: { value: "¿Qué necesita la semilla?" },
    });
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.option", { number: 1 })), {
      target: { value: "Agua" },
    });
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.option", { number: 2 })), {
      target: { value: "Una bicicleta" },
    });
    fireEvent.change(screen.getByLabelText(i18n.t("quiz:builder.explanation")), {
      target: { value: "Las semillas necesitan agua para crecer." },
    });
    fireEvent.click(screen.getByRole("button", { name: i18n.t("quiz:builder.save") }));

    await waitFor(() => expect(createTeacherQuiz).toHaveBeenCalledOnce());
    const request = vi.mocked(createTeacherQuiz).mock.calls[0][1];
    expect(request.editionId).toBe("edition-en");
    expect(request.questions[0].translations.en?.options).toEqual(["Water", "A bicycle"]);
    expect(request.questions[0].translations.es?.questionText).toBe("¿Qué necesita la semilla?");
    expect(await screen.findByText(i18n.t("quiz:builder.saved"))).toBeTruthy();
  });
});
