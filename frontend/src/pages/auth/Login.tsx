import { useState, type FormEvent } from "react";
import axios from "axios";
import { Link, useNavigate } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { useAuth } from "../../auth/AuthContext";
import type { ApiErrorResponse } from "../../types/api";

export default function Login() {
  const { t } = useTranslation("auth");
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [errorKey, setErrorKey] = useState("");
  const [submitting, setSubmitting] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorKey("");
    if (!email.trim() || !password) {
      setErrorKey("validation.required");
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      setErrorKey("validation.email");
      return;
    }

    setSubmitting(true);
    try {
      await login(email.trim(), password);
      navigate("/library", { replace: true });
    } catch (error: unknown) {
      const code = axios.isAxiosError<ApiErrorResponse>(error) ? error.response?.data.code : undefined;
      setErrorKey(code && ["INVALID_CREDENTIALS", "VALIDATION_FAILED"].includes(code)
        ? `errors.${code}`
        : "errors.generic");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="mx-auto max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
      <h1 className="text-2xl font-bold">{t("loginTitle")}</h1>
      <p className="mt-2 text-slate-600">{t("loginSubtitle")}</p>
      <form className="mt-6 space-y-4" onSubmit={(event) => void submit(event)} noValidate>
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
            autoComplete="current-password"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-start"
            id="password"
            name="password"
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
        </div>
        {errorKey && <p className="text-sm text-red-700" role="alert">{t(errorKey)}</p>}
        <button
          className="w-full rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 disabled:opacity-60"
          disabled={submitting}
          type="submit"
        >
          {t("submitLogin")}
        </button>
      </form>
      <p className="mt-5 text-sm text-slate-600">
        {t("noAccount")} <Link className="font-medium text-indigo-700 underline" to="/register">{t("switchToRegister")}</Link>
      </p>
    </section>
  );
}
