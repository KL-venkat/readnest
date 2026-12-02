import { useTranslation } from "react-i18next";
import { useState } from "react";
import { LANGUAGES } from "../i18n";
import { useAuth } from "../auth/AuthContext";
import type { LanguageCode } from "../types/api";

export function LanguageSwitcher() {
  const { i18n, t } = useTranslation("common");
  const { session, updatePreferredLanguage } = useAuth();
  const [saveError, setSaveError] = useState(false);
  const language = i18n.language.split("-")[0] as LanguageCode;

  async function changeLanguage(nextLanguage: LanguageCode) {
    setSaveError(false);
    await i18n.changeLanguage(nextLanguage);
    localStorage.setItem("readnest.language", nextLanguage);
    if (!session) return;
    try {
      await updatePreferredLanguage(nextLanguage);
    } catch {
      setSaveError(true);
    }
  }

  return (
    <div className="flex items-center gap-2">
      <label className="sr-only ms-2 me-2" htmlFor="language-switcher">{t("languageLabel")}</label>
      <select
        id="language-switcher"
        aria-label={t("languageLabel")}
        className="rounded-md border border-slate-300 bg-white px-3 py-2 text-start text-sm text-slate-800"
        value={language}
        onChange={(event) => void changeLanguage(event.target.value as LanguageCode)}
      >
        {LANGUAGES.map(({ code, nativeName }) => (
          <option key={code} value={code}>{nativeName}</option>
        ))}
      </select>
      {saveError && <span role="alert" className="text-sm text-red-700">{t("errors.preferenceSave")}</span>}
    </div>
  );
}
