import i18n, { type BackendModule } from "i18next";
import { initReactI18next } from "react-i18next";
import type { LanguageCode } from "./types/api";

export const LANGUAGES: { code: LanguageCode; nativeName: string }[] = [
  { code: "en", nativeName: "English" },
  { code: "hi", nativeName: "हिन्दी" },
  { code: "es", nativeName: "Español" },
  { code: "fr", nativeName: "Français" },
  { code: "ar", nativeName: "العربية" },
  { code: "ta", nativeName: "தமிழ்" },
];

const isLanguageCode = (code: string | null): code is LanguageCode =>
  LANGUAGES.some((language) => language.code === code);
const storedLanguage = localStorage.getItem("readnest.language");
const initialLanguage = isLanguageCode(storedLanguage) ? storedLanguage : "en";
const localeFiles = import.meta.glob<{ default: Record<string, unknown> }>("./locales/*/*.json");

const namespaceBackend: BackendModule = {
  type: "backend",
  init: () => undefined,
  read: (language, namespace, callback) => {
    const loadNamespace = localeFiles[`./locales/${language}/${namespace}.json`];
    if (!loadNamespace) {
      callback(new Error(`Missing translation namespace: ${language}/${namespace}`), null);
      return;
    }
    loadNamespace()
      .then(({ default: translations }) => callback(null, translations))
      .catch((error: unknown) => callback(error instanceof Error ? error : new Error(String(error)), null));
  },
};

function updateDocumentLanguage(language: string): void {
  document.documentElement.lang = language;
  document.documentElement.dir = language === "ar" ? "rtl" : "ltr";
  localStorage.setItem("readnest.language", language);
}

void i18n
  .use(namespaceBackend)
  .use(initReactI18next)
  .init({
    lng: initialLanguage,
    fallbackLng: "en",
    supportedLngs: LANGUAGES.map(({ code }) => code),
    ns: ["common", "auth", "library", "reader", "teacher", "quiz", "student", "assignments", "admin"],
    defaultNS: "common",
    interpolation: { escapeValue: false },
    react: { useSuspense: true },
  });

i18n.on("languageChanged", updateDocumentLanguage);
updateDocumentLanguage(initialLanguage);

export default i18n;
