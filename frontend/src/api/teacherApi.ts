import { apiClient } from "./client";
import type {
  AssignmentCompletion,
  ClassStudent,
  ReadingLevelDistribution,
  ReadingTimeReport,
  TeacherAssignment,
  TeacherClass,
  TeacherClassDetail,
  TeacherDashboard,
  TeacherStudentAlert,
  TeacherStudentProgress,
  QuizEditor,
  QuizEditorQuestion,
  TeacherQuizResult,
} from "../types/api";

export interface AssignmentRequest {
  editionId: string;
  dueDate: string | null;
  note: string | null;
  studentIds: string[] | null;
  maxQuizAttempts: number;
}

export type QuizWriteRequest = {
  editionId: string;
  questions: Omit<QuizEditorQuestion, "questionId">[];
};

export async function getTeacherDashboard(): Promise<TeacherDashboard> {
  const { data } = await apiClient.get<TeacherDashboard>("/api/teacher/dashboard");
  return data;
}

export async function getTeacherClasses(): Promise<TeacherClass[]> {
  const { data } = await apiClient.get<TeacherClass[]>("/api/teacher/classes");
  return data;
}

export async function createTeacherClass(name: string): Promise<TeacherClass> {
  const { data } = await apiClient.post<TeacherClass>("/api/teacher/classes", { name });
  return data;
}

export async function getTeacherClass(classId: string): Promise<TeacherClassDetail> {
  const { data } = await apiClient.get<TeacherClassDetail>(
    `/api/teacher/classes/${encodeURIComponent(classId)}`,
  );
  return data;
}

export async function updateTeacherClass(classId: string, name: string): Promise<TeacherClass> {
  const { data } = await apiClient.put<TeacherClass>(
    `/api/teacher/classes/${encodeURIComponent(classId)}`,
    { name },
  );
  return data;
}

export async function archiveTeacherClass(classId: string): Promise<TeacherClass> {
  const { data } = await apiClient.post<TeacherClass>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/archive`,
  );
  return data;
}

export async function regenerateJoinCode(classId: string): Promise<TeacherClass> {
  const { data } = await apiClient.post<TeacherClass>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/join-code/regenerate`,
  );
  return data;
}

export async function addClassStudent(classId: string, email: string): Promise<ClassStudent> {
  const { data } = await apiClient.post<ClassStudent>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/students`,
    { email },
  );
  return data;
}

export async function removeClassStudent(classId: string, studentId: string): Promise<void> {
  await apiClient.delete(
    `/api/teacher/classes/${encodeURIComponent(classId)}/students/${encodeURIComponent(studentId)}`,
  );
}

export async function createClassAssignment(
  classId: string,
  request: AssignmentRequest,
): Promise<TeacherAssignment> {
  const { data } = await apiClient.post<TeacherAssignment>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/assignments`,
    request,
  );
  return data;
}

export async function updateClassAssignment(
  classId: string,
  assignmentId: string,
  request: AssignmentRequest,
): Promise<TeacherAssignment> {
  const { data } = await apiClient.put<TeacherAssignment>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/assignments/${encodeURIComponent(assignmentId)}`,
    request,
  );
  return data;
}

export async function deleteClassAssignment(classId: string, assignmentId: string): Promise<void> {
  await apiClient.delete(
    `/api/teacher/classes/${encodeURIComponent(classId)}/assignments/${encodeURIComponent(assignmentId)}`,
  );
}

export async function getAssignmentCompletion(classId: string): Promise<AssignmentCompletion[]> {
  const { data } = await apiClient.get<AssignmentCompletion[]>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/reports/completion`,
  );
  return data;
}

export async function getClassReadingTime(
  classId: string,
  days: 7 | 30,
): Promise<ReadingTimeReport> {
  const { data } = await apiClient.get<ReadingTimeReport>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/reports/reading-time`,
    { params: { days } },
  );
  return data;
}

export async function getClassReadingLevels(classId: string): Promise<ReadingLevelDistribution[]> {
  const { data } = await apiClient.get<ReadingLevelDistribution[]>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/reports/reading-levels`,
  );
  return data;
}

export async function getClassAlerts(classId: string): Promise<TeacherStudentAlert[]> {
  const { data } = await apiClient.get<TeacherStudentAlert[]>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/reports/alerts`,
  );
  return data;
}

export async function getStudentProgress(
  classId: string,
  studentId: string,
): Promise<TeacherStudentProgress> {
  const { data } = await apiClient.get<TeacherStudentProgress>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/students/${encodeURIComponent(studentId)}/progress`,
  );
  return data;
}

export async function getClassProgressCsv(classId: string): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/reports/progress.csv`,
    { responseType: "blob" },
  );
  return data;
}

export async function getTeacherQuizEditor(
  classId: string,
  bookId: string,
): Promise<QuizEditor> {
  const { data } = await apiClient.get<QuizEditor>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/quizzes`,
    { params: { bookId } },
  );
  return data;
}

export async function createTeacherQuiz(
  classId: string,
  request: QuizWriteRequest,
): Promise<QuizEditor> {
  const { data } = await apiClient.post<QuizEditor>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/quizzes`,
    request,
  );
  return data;
}

export async function updateTeacherQuiz(
  classId: string,
  quizId: string,
  request: QuizWriteRequest,
): Promise<QuizEditor> {
  const { data } = await apiClient.put<QuizEditor>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/quizzes/${encodeURIComponent(quizId)}`,
    request,
  );
  return data;
}

export async function getClassQuizResults(classId: string): Promise<TeacherQuizResult[]> {
  const { data } = await apiClient.get<TeacherQuizResult[]>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/quiz-results`,
  );
  return data;
}
