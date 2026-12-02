import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import type { BookFilters, LanguageCode } from "../types/api";

export function LibraryFilters({ filters }: { filters: BookFilters }) {
  const { t, i18n } = useTranslation("library");
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get("q") ?? "";
  const [searchText, setSearchText] = useState(query);
  const interfaceLanguage = i18n.language.split("-")[0] as LanguageCode;
  const language = searchParams.get("lang") ?? interfaceLanguage;

  useEffect(() => setSearchText(query), [query]);

  useEffect(() => {
    if (searchParams.has("lang")) return;
    const next = new URLSearchParams(searchParams);
    next.set("lang", interfaceLanguage);
    setSearchParams(next, { replace: true });
  }, [interfaceLanguage, searchParams, setSearchParams]);

  useEffect(() => {
    if (searchText === query) return;
    const timer = window.setTimeout(() => {
      const next = new URLSearchParams(searchParams);
      if (searchText.trim()) next.set("q", searchText.trim());
      else next.delete("q");
      next.delete("page");
      setSearchParams(next, { replace: true });
    }, 300);
    return () => window.clearTimeout(timer);
  }, [query, searchParams, searchText, setSearchParams]);

  function updateFilter(key: "lang" | "level" | "genre", value: string) {
    const next = new URLSearchParams(searchParams);
    if (value) next.set(key, value);
    else next.delete(key);
    next.delete("page");
    setSearchParams(next);
  }

  return (
    <div className="grid gap-4 rounded-xl border border-slate-200 bg-white p-4 sm:grid-cols-2 lg:grid-cols-4">
      <div>
        <label className="mb-1 block text-sm font-medium" htmlFor="library-search">{t("searchLabel")}</label>
        <input
          className="w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
          id="library-search"
          type="search"
          placeholder={t("searchPlaceholder")}
          value={searchText}
          onChange={(event) => setSearchText(event.target.value)}
        />
      </div>
      <div>
        <label className="mb-1 block text-sm font-medium" htmlFor="filter-language">{t("filters.language")}</label>
        <select
          className="w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
          id="filter-language"
          value={language}
          onChange={(event) => updateFilter("lang", event.target.value)}
        >
          {filters.languages.map((item) => <option key={item.code} value={item.code}>{item.nameNative}</option>)}
        </select>
      </div>
      <div>
        <label className="mb-1 block text-sm font-medium" htmlFor="filter-level">{t("filters.readingLevel")}</label>
        <select
          className="w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
          id="filter-level"
          value={searchParams.get("level") ?? ""}
          onChange={(event) => updateFilter("level", event.target.value)}
        >
          <option value="">{t("filters.allLevels")}</option>
          {filters.readingLevels.map((level) => <option key={level} value={level}>{level}</option>)}
        </select>
      </div>
      <div>
        <label className="mb-1 block text-sm font-medium" htmlFor="filter-genre">{t("filters.genre")}</label>
        <select
          className="w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
          id="filter-genre"
          value={searchParams.get("genre") ?? ""}
          onChange={(event) => updateFilter("genre", event.target.value)}
        >
          <option value="">{t("filters.allGenres")}</option>
          {filters.genres.map((genre) => <option key={genre.code} value={genre.code}>{genre.name}</option>)}
        </select>
      </div>
    </div>
  );
}
