import { apiClient } from "./client";
import type {
  DictionaryEntry,
  ReadingHeartbeatRequest,
  ReadingProgress,
  ReadingSession,
  StartReadingSessionRequest,
  StudentClassJoin,
  StudentAssignment,
  StudentHome,
} from "../types/api";

export async function getStudentHome(): Promise<StudentHome> {
  const { data } = await apiClient.get<StudentHome>("/api/student/home");
  return data;
}

export async function getStudentAssignments(): Promise<StudentAssignment[]> {
  const { data } = await apiClient.get<StudentAssignment[]>("/api/student/assignments");
  return data;
}

export async function joinStudentClass(joinCode: string): Promise<StudentClassJoin> {
  const { data } = await apiClient.post<StudentClassJoin>("/api/student/classes/join", { joinCode });
  return data;
}

export async function getReadingProgress(bookId: string): Promise<ReadingProgress> {
  const { data } = await apiClient.get<ReadingProgress>(
    `/api/student/progress/${encodeURIComponent(bookId)}`,
  );
  return data;
}

export async function startReadingSession(request: StartReadingSessionRequest): Promise<ReadingSession> {
  const { data } = await apiClient.post<ReadingSession>("/api/student/reading-sessions", request);
  return data;
}

export async function sendReadingHeartbeat(
  sessionId: string,
  request: ReadingHeartbeatRequest,
): Promise<ReadingSession> {
  const { data } = await apiClient.put<ReadingSession>(
    `/api/student/reading-sessions/${encodeURIComponent(sessionId)}/heartbeat`,
    request,
  );
  return data;
}

export async function endReadingSession(sessionId: string): Promise<void> {
  await apiClient.post<void>(`/api/student/reading-sessions/${encodeURIComponent(sessionId)}/end`);
}

export async function endReadingSessionKeepalive(
  sessionId: string,
  accessToken: string,
  language: string,
): Promise<void> {
  const url = new URL(
    `/api/student/reading-sessions/${encodeURIComponent(sessionId)}/end`,
    apiClient.defaults.baseURL ?? window.location.origin,
  );
  const response = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Accept-Language": language,
    },
    keepalive: true,
  });
  if (!response.ok) throw new Error(`Reading session could not be ended (${response.status}).`);
}

export async function lookupDictionary(word: string, language: string): Promise<DictionaryEntry> {
  const { data } = await apiClient.get<DictionaryEntry>("/api/dictionary/lookup", {
    params: { word, lang: language },
  });
  return data;
}
