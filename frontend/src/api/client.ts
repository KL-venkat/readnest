import axios, { type AxiosError, type InternalAxiosRequestConfig } from "axios";
import type { AuthResponse, LanguageCode } from "../types/api";

interface ApiAuthHooks {
  getAccessToken: () => string | null;
  getRefreshToken: () => string | null;
  getLanguage: () => LanguageCode;
  onTokensRefreshed: (tokens: AuthResponse) => void;
  onAuthenticationExpired: () => void;
}

type RetriableRequestConfig = InternalAxiosRequestConfig & { retriedAfterRefresh?: boolean };

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? "http://localhost:8080",
  headers: { "Content-Type": "application/json" },
});

export type ApiWakeState = "waking" | "unavailable" | null;
type ApiWakeListener = (state: ApiWakeState) => void;

const apiWakeListeners = new Set<ApiWakeListener>();
let apiWakeState: ApiWakeState = null;
let firstApiResponseReceived = false;
let wakeTimer: ReturnType<typeof setTimeout> | null = null;

function publishApiWakeState(state: ApiWakeState): void {
  apiWakeState = state;
  for (const listener of apiWakeListeners) listener(state);
}

function finishFirstApiRequest(state: ApiWakeState): void {
  if (wakeTimer) {
    clearTimeout(wakeTimer);
    wakeTimer = null;
  }
  if (!firstApiResponseReceived) {
    firstApiResponseReceived = true;
    publishApiWakeState(state);
  }
}

export function subscribeToApiWake(listener: ApiWakeListener): () => void {
  apiWakeListeners.add(listener);
  listener(apiWakeState);
  return () => apiWakeListeners.delete(listener);
}

let authHooks: ApiAuthHooks = {
  getAccessToken: () => null,
  getRefreshToken: () => null,
  getLanguage: () => "en",
  onTokensRefreshed: () => undefined,
  onAuthenticationExpired: () => undefined,
};
let refreshInFlight: Promise<AuthResponse> | null = null;

export function configureApiAuth(hooks: ApiAuthHooks): void {
  authHooks = hooks;
}

apiClient.interceptors.request.use((config) => {
  if (!firstApiResponseReceived && !wakeTimer && typeof window !== "undefined") {
    wakeTimer = setTimeout(() => {
      wakeTimer = null;
      if (!firstApiResponseReceived && apiWakeState !== "unavailable") {
        publishApiWakeState("waking");
      }
    }, 1800);
  }
  config.headers.set("Accept-Language", authHooks.getLanguage());
  const token = authHooks.getAccessToken();
  if (token) config.headers.set("Authorization", `Bearer ${token}`);
  return config;
});

apiClient.interceptors.response.use(
  (response) => {
    finishFirstApiRequest(null);
    return response;
  },
  async (error: AxiosError) => {
    if (error.response) {
      finishFirstApiRequest(null);
    } else if (!firstApiResponseReceived) {
      if (wakeTimer) {
        clearTimeout(wakeTimer);
        wakeTimer = null;
      }
      publishApiWakeState("unavailable");
    }

    const request = error.config as RetriableRequestConfig | undefined;
    const requestUrl = request?.url ?? "";
    const isAuthRequest = /\/api\/auth\/(login|register|refresh|logout)$/.test(requestUrl);
    if (error.response?.status !== 401 || !request || request.retriedAfterRefresh || isAuthRequest) {
      return Promise.reject(error);
    }

    const refreshToken = authHooks.getRefreshToken();
    if (!refreshToken) {
      authHooks.onAuthenticationExpired();
      return Promise.reject(error);
    }

    request.retriedAfterRefresh = true;
    refreshInFlight ??= axios
      .post<AuthResponse>(
        `${apiClient.defaults.baseURL}/api/auth/refresh`,
        { refreshToken },
        { headers: { "Accept-Language": authHooks.getLanguage() } },
      )
      .then(({ data }) => {
        authHooks.onTokensRefreshed(data);
        return data;
      })
      .finally(() => {
        refreshInFlight = null;
      });

    let refreshed: AuthResponse;
    try {
      refreshed = await refreshInFlight;
    } catch (refreshError) {
      if (axios.isAxiosError(refreshError) && refreshError.response?.status === 401) {
        authHooks.onAuthenticationExpired();
      }
      return Promise.reject(refreshError);
    }

    request.headers.set("Authorization", `Bearer ${refreshed.accessToken}`);
    return apiClient(request);
  },
);
