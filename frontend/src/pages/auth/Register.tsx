import { useState, type FormEvent } from "react";
import axios from "axios";
import { Link, useNavigate } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { useAuth } from "../../auth/AuthContext";
import i18n from "../../i18n";
import type { ApiErrorResponse, LanguageCode } from "../../types/api";

export default function Register() {
  const { t } = useTranslation("auth");
  const { register } = useAuth();
  const navigate = useNavigate();
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [errorKey, setErrorKey] = useState("");
  const [submitting, setSubmitting] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorKey("");
    if (!displayName.trim() || !email.trim() || !password) {
      setErrorKey("validation.required");
      return;
    }
    if (displayName.trim().length > 120) {
      setErrorKey("validation.displayName");
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      setErrorKey("validation.email");
      return;
    }
    if (password.length < 12) {
      setErrorKey("validation.passwordMin");
      return;
    }
    if (password.length > 72) {
      setErrorKey("validation.passwordMax");
      return;
    }

    setSubmitting(true);
    try {
      await register(
        displayName.trim(),
        email.trim(),
        password,
        i18n.language.split("-")[0] as LanguageCode,
      );
      navigate("/library", { replace: true });
    } catch (error: unknown) {
      const code = axios.isAxiosError<ApiErrorResponse>(error) ? error.response?.data.code : undefined;
      setErrorKey(code && ["EMAIL_EXISTS", "VALIDATION_FAILED"].includes(code)
        ? `errors.${code}`
        : "errors.generic");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="mx-auto max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
      <h1 className="text-2xl font-bold">{t("registerTitle")}</h1>
      <p className="mt-2 text-slate-600">{t("registerSubtitle")}</p>
      <form className="mt-6 space-y-4" onSubmit={(event) => void submit(event)} noValidate>
        <div>
          <label className="mb-1 block text-sm font-medium" htmlFor="displayName">{t("displayName")}</label>
          <input
            autoComplete="name"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-start"
            id="displayName"
            name="displayName"
            value={displayName}
            onChange={(event) => setDisplayName(event.target.value)}
            required
          />
        </div>
        <div>
          <label className="mb-1 block text-sm font-medium" htmlFor="email">{t("email")}</label>
          <input
            autoComplete="email"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-start"
            id="email"
            name="email"
            type="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            required
          />
        </div>
        <div>
          <label className="mb-1 block text-sm font-medium" htmlFor="password">{t("password")}</label>
          <input
            autoComplete="new-password"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-start"
            id="password"
            name="password"
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
            minLength={12}
            maxLength={72}
          />
        </div>
        {errorKey && <p className="text-sm text-red-700" role="alert">{t(errorKey)}</p>}
        <button
          className="w-full rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 disabled:opacity-60"
          disabled={submitting}
          type="submit"
        >
          {t("submitRegister")}
        </button>
      </form>
      <p className="mt-5 text-sm text-slate-600">
        {t("hasAccount")} <Link className="font-medium text-indigo-700 underline" to="/login">{t("switchToLogin")}</Link>
      </p>
    </section>
  );
}
