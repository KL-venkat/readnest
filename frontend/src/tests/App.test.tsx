import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { AuthContext, type AuthContextValue } from "../auth/AuthContext";
import { ProtectedRoute } from "../auth/ProtectedRoute";
import { LanguageSwitcher } from "../components/LanguageSwitcher";
import i18n from "../i18n";
import type { AuthResponse, Role } from "../types/api";

const authenticatedSession = (role: Role): AuthResponse => ({
  accessToken: "test-access-token",
  refreshToken: "test-refresh-token",
  tokenType: "Bearer",
  expiresIn: 900,
  user: {
    id: "reader-id",
    email: "reader@example.test",
    displayName: "Sample Reader",
    role,
    preferredLanguageCode: "en",
  },
});

function authValue(session: AuthResponse | null): AuthContextValue {
  return {
    session,
    loading: false,
    authError: null,
    login: vi.fn().mockResolvedValue(undefined),
    register: vi.fn().mockResolvedValue(undefined),
    logout: vi.fn().mockResolvedValue(undefined),
    updatePreferredLanguage: vi.fn().mockResolvedValue(undefined),
    clearAuthError: vi.fn(),
  };
}

function renderWithAuth(ui: React.ReactNode, value = authValue(null)) {
  return render(<AuthContext.Provider value={value}>{ui}</AuthContext.Provider>);
}

beforeEach(async () => {
  localStorage.clear();
  await i18n.changeLanguage("en");
  document.documentElement.dir = "ltr";
  document.documentElement.lang = "en";
});

afterEach(() => {
  cleanup();
});

describe("language selection", () => {
  it("changes locale and stores the selected language", async () => {
    const auth = authValue(authenticatedSession("STUDENT"));
    renderWithAuth(<LanguageSwitcher />, auth);

    fireEvent.change(await screen.findByRole("combobox", { name: i18n.t("common:languageLabel") }), {
      target: { value: "fr" },
    });

    await waitFor(() => expect(i18n.language).toBe("fr"));
    expect(localStorage.getItem("readnest.language")).toBe("fr");
    expect(document.documentElement.lang).toBe("fr");
    await waitFor(() => expect(auth.updatePreferredLanguage).toHaveBeenCalledWith("fr"));
  });

  it("switches the document to right-to-left Arabic", async () => {
    renderWithAuth(<LanguageSwitcher />);

    fireEvent.change(await screen.findByRole("combobox", { name: i18n.t("common:languageLabel") }), {
      target: { value: "ar" },
    });

    await waitFor(() => {
      expect(document.documentElement.lang).toBe("ar");
      expect(document.documentElement.dir).toBe("rtl");
    });
  });
});

describe("protected routes", () => {
  function renderProtectedRoute(role: Role | null) {
    return renderWithAuth(
      <MemoryRouter initialEntries={["/protected"]}>
        <Routes>
          <Route path="/" element={<p>{i18n.t("common:brand")}</p>} />
          <Route path="/login" element={<p>{i18n.t("auth:loginTitle")}</p>} />
          <Route
            path="/protected"
            element={
              <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                <p>{i18n.t("common:nav.teacher")}</p>
              </ProtectedRoute>
            }
          />
        </Routes>
      </MemoryRouter>,
      authValue(role ? authenticatedSession(role) : null),
    );
  }

  it("renders a page for an allowed role", async () => {
    renderProtectedRoute("TEACHER");

    expect(await screen.findByText(i18n.t("common:nav.teacher"))).toBeTruthy();
  });

  it("redirects users with a disallowed role", async () => {
    renderProtectedRoute("STUDENT");

    expect(await screen.findByText(i18n.t("common:brand"))).toBeTruthy();
  });

  it("redirects unauthenticated users to sign in", async () => {
    renderProtectedRoute(null);

    expect(await screen.findByText(i18n.t("auth:loginTitle"))).toBeTruthy();
  });
});
