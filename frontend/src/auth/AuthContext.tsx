import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import axios from "axios";
import { configureApiAuth } from "../api/client";
import {
  endSession,
  getCurrentUser,
  loginAccount,
  registerAccount,
  updatePreferredLanguage as savePreferredLanguage,
} from "../api/authApi";
import i18n from "../i18n";
import type { AuthResponse, LanguageCode, UserProfile } from "../types/api";

const STORAGE_KEY = "readnest.session";

export interface AuthContextValue {
  session: AuthResponse | null;
  loading: boolean;
  authError: string | null;
  login: (email: string, password: string) => Promise<void>;
  register: (displayName: string, email: string, password: string, language: LanguageCode) => Promise<void>;
  logout: () => Promise<void>;
  updatePreferredLanguage: (language: LanguageCode) => Promise<void>;
  clearAuthError: () => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

function readStoredSession(): AuthResponse | null {
  const stored = localStorage.getItem(STORAGE_KEY);
  if (!stored) return null;
  try {
    return JSON.parse(stored) as AuthResponse;
  } catch {
    localStorage.removeItem(STORAGE_KEY);
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSessionState] = useState<AuthResponse | null>(readStoredSession);
  const [loading, setLoading] = useState(Boolean(session));
  const [authError, setAuthError] = useState<string | null>(null);
  const sessionRef = useRef(session);
  const bootstrapped = useRef(false);

  const setSession = useCallback((next: AuthResponse | null) => {
    sessionRef.current = next;
    setSessionState(next);
    if (next) localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
    else localStorage.removeItem(STORAGE_KEY);
  }, []);

  const clearAuthError = useCallback(() => setAuthError(null), []);

  useEffect(() => {
    configureApiAuth({
      getAccessToken: () => sessionRef.current?.accessToken ?? null,
      getRefreshToken: () => sessionRef.current?.refreshToken ?? null,
      getLanguage: () => (i18n.language.split("-")[0] as LanguageCode) ?? "en",
      onTokensRefreshed: setSession,
      onAuthenticationExpired: () => setSession(null),
    });
  }, [setSession]);

  useEffect(() => {
    if (bootstrapped.current) return;
    bootstrapped.current = true;
    if (!sessionRef.current) return;
    getCurrentUser()
      .then((user) => {
        const currentSession = sessionRef.current;
        if (currentSession) setSession({ ...currentSession, user });
      })
      .catch((error: unknown) => {
        if (axios.isAxiosError(error) && error.response?.status !== 401) {
          setAuthError("common:errors.connection");
        }
      })
      .finally(() => setLoading(false));
  }, [setSession]);

  useEffect(() => {
    const language = session?.user.preferredLanguageCode;
    if (language && language !== i18n.language) {
      void i18n.changeLanguage(language);
      localStorage.setItem("readnest.language", language);
    }
  }, [session?.user.preferredLanguageCode]);

  const login = useCallback(async (email: string, password: string) => {
    setSession(await loginAccount({ email, password }));
  }, [setSession]);

  const register = useCallback(async (
    displayName: string,
    email: string,
    password: string,
    preferredLanguageCode: LanguageCode,
  ) => {
    setSession(await registerAccount({
      displayName,
      email,
      password,
      preferredLanguageCode,
    }));
  }, [setSession]);

  const logout = useCallback(async () => {
    const currentSession = sessionRef.current;
    try {
      if (currentSession) {
        await endSession({ refreshToken: currentSession.refreshToken });
      }
    } finally {
      setSession(null);
    }
  }, [setSession]);

  const updatePreferredLanguage = useCallback(async (language: LanguageCode) => {
    if (!sessionRef.current) return;
    const user = await savePreferredLanguage({ preferredLanguageCode: language });
    const currentSession = sessionRef.current;
    if (currentSession) setSession({ ...currentSession, user });
  }, [setSession]);

  return (
    <AuthContext.Provider
      value={{ session, loading, authError, login, register, logout, updatePreferredLanguage, clearAuthError }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used within AuthProvider");
  return context;
}
