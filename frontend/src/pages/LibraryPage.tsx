import { useQuery } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getBookFilters, getLibrary } from "../api/bookApi";
import { LibraryFilters } from "../components/LibraryFilters";
import { PageState } from "../components/PageState";
import type { LanguageCode } from "../types/api";

export function LibraryPage() {
  const { t, i18n } = useTranslation("library");
  const [searchParams, setSearchParams] = useSearchParams();
  const language = searchParams.get("lang") ?? (i18n.language.split("-")[0] as LanguageCode);
  const readingLevel = searchParams.get("level") ?? undefined;
  const genre = searchParams.get("genre") ?? undefined;
  const search = searchParams.get("q") ?? "";
  const page = Math.max(0, Number.parseInt(searchParams.get("page") ?? "0", 10) || 0);
  const filtersQuery = useQuery({
    queryKey: ["book-filters", language],
    queryFn: () => getBookFilters(language),
  });
  const booksQuery = useQuery({
    queryKey: ["books", language, readingLevel, genre, search, page],
    queryFn: () => getLibrary({
      lang: language,
      level: readingLevel,
      genre,
      q: search || undefined,
      page,
      size: 12,
    }),
  });

  return (
    <section>
      <div className="mb-6">
        <h1 className="text-3xl font-bold">{t("title")}</h1>
        <p className="mt-2 text-slate-600">{t("description")}</p>
      </div>
      {filtersQuery.isPending && <PageState kind="loading" />}
      {filtersQuery.isError && <PageState kind="error" onRetry={() => void filtersQuery.refetch()} />}
      {filtersQuery.isSuccess && <LibraryFilters filters={filtersQuery.data} />}
      {booksQuery.isPending && (
        <section className="mt-6" aria-label={t("loadingBooks")} role="status">
          <ul className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {Array.from({ length: 6 }, (_, index) => (
              <li className="animate-pulse overflow-hidden rounded-xl border border-slate-200 bg-white p-5" key={index}>
                <div className="h-40 rounded-md bg-slate-200" />
                <div className="mt-4 h-5 w-3/4 rounded bg-slate-200" />
                <div className="mt-3 h-4 rounded bg-slate-100" />
                <div className="mt-2 h-4 w-2/3 rounded bg-slate-100" />
              </li>
            ))}
          </ul>
        </section>
      )}
      {booksQuery.isError && <PageState kind="error" onRetry={() => void booksQuery.refetch()} />}
      {booksQuery.isSuccess && booksQuery.data.content.length === 0 && (
        <p className="rounded-xl border border-slate-200 bg-white p-8 text-center text-slate-600">{t("empty")}</p>
      )}
      {booksQuery.isSuccess && booksQuery.data.content.length > 0 && (
        <ul className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {booksQuery.data.content.map((book) => (
            <li className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm" key={book.editionId}>
              {book.coverUrl && (
                <img alt={book.title} className="h-48 w-full object-cover" loading="lazy" src={book.coverUrl} />
              )}
              <div className="py-5 ps-5 pe-5">
                <h2 className="text-xl font-semibold">
                  <Link className="rounded-sm focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" to={`/books/${book.bookId}`}>
                    {book.title}
                  </Link>
                </h2>
                <p className="mt-2 line-clamp-3 text-sm text-slate-600">{book.description}</p>
                <p className="mt-3 text-sm text-slate-600">
                  {t("levelValue", { level: book.readingLevel ?? t("unspecified") })}
                </p>
                <div className="mt-2 flex flex-wrap gap-2" aria-label={t("languages")}>
                  {book.availableLanguages.map((item) => (
                    <span className="rounded-full bg-slate-100 px-2 py-1 text-xs text-slate-700" key={item.code}>
                      {item.nameNative}
                    </span>
                  ))}
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}
      {booksQuery.isSuccess && booksQuery.data.totalPages > 1 && (
        <nav className="mt-8 flex items-center justify-center gap-4" aria-label={t("pagination.navigation")}>
          <button
            className="rounded-md border border-slate-300 px-4 py-2 text-sm font-medium hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700 disabled:opacity-50"
            disabled={booksQuery.data.first}
            onClick={() => {
              const next = new URLSearchParams(searchParams);
              next.set("page", String(page - 1));
              setSearchParams(next);
            }}
          >
            {t("pagination.previous")}
          </button>
          <span aria-live="polite">{t("pagination.page", { page: page + 1, count: booksQuery.data.totalPages })}</span>
          <button
            className="rounded-md border border-slate-300 px-4 py-2 text-sm font-medium hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700 disabled:opacity-50"
            disabled={booksQuery.data.last}
            onClick={() => {
              const next = new URLSearchParams(searchParams);
              next.set("page", String(page + 1));
              setSearchParams(next);
            }}
          >
            {t("pagination.next")}
          </button>
        </nav>
      )}
    </section>
  );
}
