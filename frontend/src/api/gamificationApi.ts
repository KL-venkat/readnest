import { apiClient } from "./client";
import type { ClassLeaderboard, StudentBadges, StudentLeaderboards } from "../types/api";

export async function getStudentBadges(): Promise<StudentBadges> {
  const { data } = await apiClient.get<StudentBadges>("/api/student/badges");
  return data;
}

export async function getStudentLeaderboards(): Promise<StudentLeaderboards> {
  const { data } = await apiClient.get<StudentLeaderboards>("/api/student/leaderboards");
  return data;
}

export async function getTeacherLeaderboard(classId: string): Promise<ClassLeaderboard> {
  const { data } = await apiClient.get<ClassLeaderboard>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/leaderboard`,
  );
  return data;
}

export async function setTeacherLeaderboardEnabled(
  classId: string,
  enabled: boolean,
): Promise<ClassLeaderboard> {
  const { data } = await apiClient.put<ClassLeaderboard>(
    `/api/teacher/classes/${encodeURIComponent(classId)}/leaderboard`,
    { enabled },
  );
  return data;
}
