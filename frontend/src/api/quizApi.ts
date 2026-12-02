import axios from "axios";
import { apiClient } from "./client";
import type { StudentQuiz, StudentQuizAttempt, StudentQuizCatalogItem } from "../types/api";

interface ApiErrorResponse {
  code?: string;
}

export async function getStudentQuizzes(): Promise<StudentQuizCatalogItem[]> {
  const { data } = await apiClient.get<StudentQuizCatalogItem[]>("/api/student/quizzes");
  return data;
}

export async function getStudentQuizForBook(
  bookId: string,
  assignmentId?: string | null,
): Promise<StudentQuiz | null> {
  try {
    const { data } = await apiClient.get<StudentQuiz>(
      `/api/student/quizzes/books/${encodeURIComponent(bookId)}`,
      { params: assignmentId ? { assignmentId } : undefined },
    );
    return data;
  } catch (error) {
    if (
      axios.isAxiosError<ApiErrorResponse>(error)
      && error.response?.status === 404
      && error.response.data.code === "QUIZ_NOT_FOUND"
    ) {
      return null;
    }
    throw error;
  }
}

export async function startStudentQuizAttempt(
  quizId: string,
  assignmentId: string | null,
): Promise<StudentQuizAttempt> {
  const { data } = await apiClient.post<StudentQuizAttempt>(
    `/api/student/quizzes/${encodeURIComponent(quizId)}/attempts`,
    { assignmentId },
  );
  return data;
}

export async function getStudentQuizAttempt(attemptId: string): Promise<StudentQuizAttempt> {
  const { data } = await apiClient.get<StudentQuizAttempt>(
    `/api/student/quiz-attempts/${encodeURIComponent(attemptId)}`,
  );
  return data;
}

export async function submitStudentQuizAttempt(
  attemptId: string,
  answers: { questionId: string; selectedOptionIndex: number }[],
): Promise<StudentQuizAttempt> {
  const { data } = await apiClient.post<StudentQuizAttempt>(
    `/api/student/quiz-attempts/${encodeURIComponent(attemptId)}/submit`,
    { answers },
  );
  return data;
}

