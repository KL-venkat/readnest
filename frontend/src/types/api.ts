export type Role = "STUDENT" | "TEACHER" | "ADMIN";

export type LanguageCode = "en" | "hi" | "es" | "fr" | "ar" | "ta";

export interface UserProfile {
  id: string;
  email: string;
  displayName: string;
  role: Role;
  preferredLanguageCode: LanguageCode;
}

export interface AdminUser extends UserProfile {
  enabled: boolean;
  createdAt: string;
}

export interface AdminLanguage extends AvailableLanguage {
  nameEnglish: string;
  enabled: boolean;
}

export type EditionStatus = "DRAFT" | "PUBLISHED";

export interface AdminBookEdition {
  id: string;
  bookId: string;
  languageCode: LanguageCode | string;
  title: string;
  description: string;
  coverUrl: string | null;
  readingLevel: string | null;
  pageCount: number;
  license: string;
  sourceUrl: string;
  status: EditionStatus;
}

export interface AdminBook {
  id: string;
  genreCodes: string[];
  editions: AdminBookEdition[];
}

export interface AdminBookPage {
  id: string;
  pageNumber: number;
  textContent: string;
  imageUrl: string | null;
  audioUrl: string | null;
}

export interface PageImportError {
  row: number;
  field: string;
  code: string;
}

export interface PageImportResult {
  validCount: number;
  importedCount: number;
  replacedExistingPages: boolean;
  errors: PageImportError[];
}

export interface AdminAuditEntry {
  id: string;
  actorEmail: string;
  action: string;
  resourceType: string;
  resourceId: string | null;
  details: Record<string, unknown>;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserProfile;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface AvailableLanguage {
  code: string;
  nameNative: string;
  direction: string;
}

export interface BookGenre {
  code: string;
  name: string;
}

export interface BookSummary {
  bookId: string;
  editionId: string;
  languageCode: string;
  title: string;
  description: string;
  coverUrl: string | null;
  readingLevel: string | null;
  pageCount: number;
  license: string;
  sourceUrl: string;
  availableLanguages: AvailableLanguage[];
  genres: BookGenre[];
}

export interface BookPage {
  bookId: string;
  editionId: string;
  languageCode: LanguageCode;
  direction: "LTR" | "RTL";
  pageNumber: number;
  pageCount: number;
  textContent: string;
  imageUrl: string | null;
  audioUrl: string | null;
}

export interface BookFilters {
  languages: AvailableLanguage[];
  readingLevels: string[];
  genres: BookGenre[];
}

export interface ContinueReading {
  book: BookSummary;
  lastPage: number;
}

export interface ReadingStreak {
  currentDays: number;
  longestDays: number;
  lastReadDate: string | null;
}

export type AssignmentStatus = "NOT_STARTED" | "IN_PROGRESS" | "COMPLETED" | "OVERDUE";

export interface StudentAssignment {
  assignmentId: string;
  className: string;
  dueDate: string | null;
  note: string | null;
  maxQuizAttempts: number;
  status: AssignmentStatus;
  book: BookSummary;
}

export interface StudentClassJoin {
  classId: string;
  className: string;
  teacherName: string;
  joinedAt: string;
}

export interface TeacherClass {
  id: string;
  name: string;
  joinCode: string;
  createdAt: string;
  archivedAt: string | null;
  leaderboardEnabled: boolean;
  studentCount: number;
  assignmentCount: number;
}

export interface ClassStudent {
  studentId: string;
  displayName: string;
  email: string;
  joinedAt: string;
  lastActivityDate: string | null;
  readingLevel: string;
  secondsSpent: number;
  completedAssignments: number;
  totalAssignments: number;
  status: "NOT_STARTED" | "IN_PROGRESS" | "COMPLETED";
}

export interface TeacherAssignment {
  assignmentId: string;
  classId: string;
  book: BookSummary;
  dueDate: string | null;
  note: string | null;
  maxQuizAttempts: number;
  completedStudents: number;
  totalStudents: number;
  completionRate: number;
  studentIds: string[];
}

export interface TeacherClassDetail {
  classroom: TeacherClass;
  students: ClassStudent[];
  assignments: TeacherAssignment[];
}

export interface AssignmentCompletion {
  assignmentId: string;
  classId: string;
  className: string;
  bookTitle: string;
  dueDate: string | null;
  completedStudents: number;
  totalStudents: number;
  completionRate: number;
}

export interface DailyReadingTime {
  date: string;
  seconds: number;
}

export interface ReadingLevelDistribution {
  readingLevel: string;
  studentCount: number;
}

export interface TeacherDashboard {
  classCount: number;
  studentCount: number;
  activeReadersThisWeek: number;
  overdueAssignments: number;
  completionByAssignment: AssignmentCompletion[];
  readingTimeTrend: DailyReadingTime[];
  levelDistribution: ReadingLevelDistribution[];
  classes: TeacherClass[];
}

export interface TeacherStudentAlert {
  studentId: string;
  displayName: string;
  email: string;
  lastActivityDate: string | null;
  inactiveDays: number | null;
  overdueAssignmentCount: number;
}

export interface ReadingTimeReport {
  days: 7 | 30;
  dailyTotals: DailyReadingTime[];
  studentDailyTotals: {
    studentId: string;
    displayName: string;
    date: string;
    seconds: number;
  }[];
}

export interface BookReadingHistory {
  bookId: string;
  title: string;
  readingLevel: string | null;
  status: "NOT_STARTED" | "IN_PROGRESS" | "COMPLETED";
  lastPage: number;
  pageCount: number;
  secondsSpent: number;
  lastActivityAt: string;
}

export interface QuizScore {
  attemptId: string;
  bookTitle: string;
  score: number;
  completedAt: string | null;
}

export interface TeacherStudentProgress {
  studentId: string;
  displayName: string;
  email: string;
  lastActivityDate: string | null;
  readingHistory: BookReadingHistory[];
  quizScores: QuizScore[];
}

export interface StudentHome {
  readingLevel: string;
  continueReading: ContinueReading[];
  assignmentsDueSoon: StudentAssignment[];
  streak: ReadingStreak;
  recommendations: BookSummary[];
}

export interface ReadingProgress {
  bookId: string;
  lastPage: number;
  pageCount: number;
  status: "NOT_STARTED" | "IN_PROGRESS" | "COMPLETED";
  updatedAt: string | null;
}

export interface ReadingSession {
  sessionId: string;
  bookId: string;
  editionId: string;
  lastPage: number;
  pageCount: number;
  status: "IN_PROGRESS" | "COMPLETED";
  newlyEarnedBadgeCodes: string[];
}

export interface StartReadingSessionRequest {
  editionId: string;
  timeZone?: string;
}

export interface ReadingHeartbeatRequest {
  currentPage: number;
}

export interface DictionaryEntry {
  word: string;
  languageCode: LanguageCode;
  definition: string;
}

export interface ApiErrorResponse {
  code: string;
  message: string;
  path: string;
  details: Record<string, string>;
}

export type QuizQuestionType = "MULTIPLE_CHOICE" | "TRUE_FALSE";

export interface StudentQuizCatalogItem {
  quizId: string;
  bookId: string;
  bookTitle: string;
  languageUsed: LanguageCode;
  fellBackToEnglish: boolean;
  assignmentId: string | null;
  questionCount: number;
  attemptsRemaining: number | null;
}

export interface StudentQuiz {
  quizId: string;
  bookId: string;
  assignmentId: string | null;
  requestedLanguage: LanguageCode;
  languageUsed: LanguageCode;
  fellBackToEnglish: boolean;
  questionCount: number;
  attemptsRemaining: number | null;
}

export interface StudentQuizQuestion {
  questionId: string;
  type: QuizQuestionType;
  questionText: string;
  options: string[];
  sortOrder: number;
}

export interface QuizAnswerResult {
  questionId: string;
  type: QuizQuestionType;
  questionText: string;
  options: string[];
  selectedOptionIndex: number;
  correctOptionIndex: number;
  correct: boolean;
  explanation: string;
  sortOrder: number;
}

export interface StudentQuizAttempt {
  attemptId: string;
  quizId: string;
  languageUsed: LanguageCode;
  completed: boolean;
  score: number | null;
  timeTakenSeconds: number | null;
  questions: StudentQuizQuestion[];
  results: QuizAnswerResult[];
  newlyEarnedBadgeCodes: string[];
}

export interface QuizTranslation {
  questionText: string;
  explanation: string;
  options: string[];
}

export interface QuizEditorQuestion {
  questionId: string | null;
  type: QuizQuestionType;
  correctOptionIndex: number;
  sortOrder: number;
  translations: Partial<Record<LanguageCode, QuizTranslation>>;
}

export interface QuizEditor {
  quizId: string | null;
  bookId: string;
  bookTitle: string;
  questions: QuizEditorQuestion[];
}

export interface TeacherQuizResult {
  attemptId: string;
  studentId: string;
  studentName: string;
  quizId: string;
  bookTitle: string;
  score: number | null;
  timeTakenSeconds: number | null;
  completedAt: string | null;
}

export interface StudentBadge {
  code: string;
  name: string;
  description: string;
  earned: boolean;
  awardedAt: string | null;
}

export interface StudentBadges {
  streak: ReadingStreak;
  badges: StudentBadge[];
}

export interface LeaderboardEntry {
  studentId: string;
  firstName: string;
  points: number;
  rank: number;
}

export interface ClassLeaderboard {
  classId: string;
  className: string;
  enabled: boolean;
  entries: LeaderboardEntry[];
}

export interface StudentLeaderboards {
  classes: ClassLeaderboard[];
}
