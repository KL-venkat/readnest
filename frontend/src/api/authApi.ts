import { apiClient } from "./client";
import type { AuthResponse, LanguageCode, UserProfile } from "../types/api";

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest extends LoginRequest {
  displayName: string;
  preferredLanguageCode: LanguageCode;
}

export interface RefreshRequest {
  refreshToken: string;
}

export interface PreferredLanguageRequest {
  preferredLanguageCode: LanguageCode;
}

export async function loginAccount(request: LoginRequest): Promise<AuthResponse> {
  const { data } = await apiClient.post<AuthResponse>("/api/auth/login", request);
  return data;
}

export async function registerAccount(request: RegisterRequest): Promise<AuthResponse> {
  const { data } = await apiClient.post<AuthResponse>("/api/auth/register", request);
  return data;
}

export async function refreshSession(request: RefreshRequest): Promise<AuthResponse> {
  const { data } = await apiClient.post<AuthResponse>("/api/auth/refresh", request);
  return data;
}

export async function endSession(request: RefreshRequest): Promise<void> {
  await apiClient.post<void>("/api/auth/logout", request);
}

export async function getCurrentUser(): Promise<UserProfile> {
  const { data } = await apiClient.get<UserProfile>("/api/auth/me");
  return data;
}

export async function updatePreferredLanguage(request: PreferredLanguageRequest): Promise<UserProfile> {
  const { data } = await apiClient.put<UserProfile>("/api/auth/preferred-language", request);
  return data;
}
