import { useQuery } from "@tanstack/react-query";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getBook, getBookEditions } from "../../api/bookApi";
import { getReadingProgress } from "../../api/studentApi";
import { PageState } from "../../components/PageState";
import type { LanguageCode } from "../../types/api";

function safeSourceUrl(value: string): string | null {
  try {
    const url = new URL(value);
    return url.protocol === "http:" || url.protocol === "https:" ? url.href : null;
  } catch {
    return null;
  }
}

export default function BookDetail() {
  const { bookId } = useParams<{ bookId: string }>();
  const [searchParams] = useSearchParams();
  const assignmentId = searchParams.get("assignmentId");
  const { t, i18n } = useTranslation("library");
  const language = i18n.language.split("-")[0] as LanguageCode;
  const bookQuery = useQuery({
    queryKey: ["book", bookId, language],
    queryFn: () => getBook(bookId!, language),
    enabled: Boolean(bookId),
  });
  const editionsQuery = useQuery({
    queryKey: ["book-editions", bookId],
    queryFn: () => getBookEditions(bookId!),
    enabled: Boolean(bookId),
  });
  const progressQuery = useQuery({
    queryKey: ["reading-progress", bookId],
    queryFn: () => getReadingProgress(bookId!),
    enabled: Boolean(bookId),
  });

  if (bookQuery.isPending || editionsQuery.isPending) return <PageState kind="loading" />;
  if (bookQuery.isError || editionsQuery.isError) {
    return <PageState kind="error" onRetry={() => {
      void bookQuery.refetch();
      void editionsQuery.refetch();
    }} />;
  }

  const book = bookQuery.data;
  const sourceUrl = safeSourceUrl(book.sourceUrl);
  const continueReading = progressQuery.data?.status === "IN_PROGRESS";

  return (
    <article className="overflow-hidden rounded-2xl border border-slate-200 bg-white">
      <div className="grid gap-8 p-6 md:grid-cols-[minmax(0,1fr)_2fr] md:p-8">
        <div>
          {book.coverUrl
            ? <img alt={book.title} className="w-full rounded-xl object-cover" src={book.coverUrl} />
            : <div aria-hidden="true" className="flex aspect-[3/4] items-center justify-center rounded-xl bg-slate-100" />}
        </div>
        <div>
          <h1 className="text-3xl font-bold">{book.title}</h1>
          {book.readingLevel && <p className="mt-2 text-slate-600">{t("levelValue", { level: book.readingLevel })}</p>}
          <section className="mt-6" aria-labelledby="book-description-heading">
            <h2 className="text-xl font-semibold" id="book-description-heading">{t("detail.description")}</h2>
            <p className="mt-2 leading-7 text-slate-700">{book.description}</p>
          </section>
          <section className="mt-6" aria-labelledby="book-genres-heading">
            <h2 className="font-semibold" id="book-genres-heading">{t("detail.genres")}</h2>
            <ul className="mt-2 flex flex-wrap gap-2">
              {book.genres.map((genre) => (
                <li className="rounded-full bg-slate-100 px-3 py-1 text-sm" key={genre.code}>{genre.name}</li>
              ))}
            </ul>
          </section>
          <dl className="mt-6 space-y-3 text-sm">
            <div>
              <dt className="font-semibold">{t("detail.license")}</dt>
              <dd className="mt-1 text-slate-700">{book.license}</dd>
            </div>
            <div>
              <dt className="font-semibold">{t("detail.source")}</dt>
              <dd className="mt-1">
                {sourceUrl
                  ? <a className="break-all text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" href={sourceUrl} rel="noreferrer" target="_blank">{book.sourceUrl}</a>
                  : <span className="break-all text-slate-700">{book.sourceUrl}</span>}
              </dd>
            </div>
          </dl>
          {progressQuery.isError && <p className="mt-4 text-sm text-red-700" role="alert">{t("detail.progressError")}</p>}
          <Link
            className="mt-6 inline-flex rounded-md bg-indigo-700 px-5 py-3 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700"
            to={`/reader/${book.bookId}?edition=${encodeURIComponent(book.editionId)}${continueReading && progressQuery.data ? `&page=${progressQuery.data.lastPage}` : ""}${assignmentId ? `&assignmentId=${encodeURIComponent(assignmentId)}` : ""}`}
          >
            {continueReading ? t("detail.continue") : t("detail.start")}
          </Link>
        </div>
      </div>
      <section className="border-t border-slate-200 p-6 md:p-8" aria-labelledby="available-editions-heading">
        <h2 className="text-xl font-semibold" id="available-editions-heading">{t("detail.editions")}</h2>
        <ul className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {editionsQuery.data.map((edition) => (
            <li className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 p-4" key={edition.editionId}>
              <span>{edition.availableLanguages.find(({ code }) => code === edition.languageCode)?.nameNative ?? edition.languageCode}</span>
              <Link
                className="font-medium text-indigo-700 underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                to={`/reader/${book.bookId}?edition=${encodeURIComponent(edition.editionId)}${assignmentId ? `&assignmentId=${encodeURIComponent(assignmentId)}` : ""}`}
              >
                {t("detail.readEdition")}
              </Link>
            </li>
          ))}
        </ul>
      </section>
    </article>
  );
}
