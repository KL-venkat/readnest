import { useEffect, useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import {
  createAdminBook,
  createAdminEdition,
  createAdminPage,
  deleteAdminPage,
  getAdminBook,
  getAdminBooks,
  getAdminLanguages,
  getAdminPages,
  reorderAdminPages,
  updateAdminBook,
  updateAdminEdition,
  uploadAdminCover,
  type AdminBookEditionRequest,
  type AdminPageRequest,
} from "../../api/adminApi";
import { AdminNavigation } from "../../components/AdminNavigation";
import { PageState } from "../../components/PageState";
import ImportPagesDialog from "./ImportPagesDialog";
import type { AdminBookPage, EditionStatus } from "../../types/api";

const inputClass = "mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700";
const initialEdition: AdminBookEditionRequest = {
  languageCode: "en",
  title: "",
  description: "",
  coverUrl: "",
  readingLevel: "",
  pageCount: 0,
  license: "CC0-1.0",
  sourceUrl: "",
  status: "DRAFT",
};
const initialPage: AdminPageRequest = { pageNumber: 1, textContent: "", imageUrl: "", audioUrl: "" };

export default function AdminBooks() {
  const { t } = useTranslation("admin");
  const queryClient = useQueryClient();
  const [bookPage, setBookPage] = useState(0);
  const [status, setStatus] = useState<EditionStatus | "">("");
  const [language, setLanguage] = useState("");
  const [selectedBookId, setSelectedBookId] = useState<string | null>(null);
  const [selectedEditionId, setSelectedEditionId] = useState<string | null>(null);
  const [genreCodes, setGenreCodes] = useState("");
  const [editionForm, setEditionForm] = useState<AdminBookEditionRequest>(initialEdition);
  const [pageForm, setPageForm] = useState<AdminPageRequest>(initialPage);
  const [showImportDialog, setShowImportDialog] = useState(false);

  const booksQuery = useQuery({
    queryKey: ["admin-books", bookPage, status, language],
    queryFn: () => getAdminBooks({ page: bookPage, size: 10, status, language }),
  });
  const languagesQuery = useQuery({ queryKey: ["admin-languages"], queryFn: getAdminLanguages });
  const bookQuery = useQuery({
    queryKey: ["admin-book", selectedBookId],
    queryFn: () => getAdminBook(selectedBookId!),
    enabled: Boolean(selectedBookId),
  });
  const selectedBook = bookQuery.data;
  const selectedEdition = selectedBook?.editions.find((edition) => edition.id === selectedEditionId);
  const pagesQuery = useQuery({
    queryKey: ["admin-pages", selectedBookId, selectedEditionId],
    queryFn: () => getAdminPages(selectedBookId!, selectedEditionId!),
    enabled: Boolean(selectedBookId && selectedEditionId),
  });

  useEffect(() => {
    if (!selectedBookId && booksQuery.data?.content[0]) {
      setSelectedBookId(booksQuery.data.content[0].id);
      setSelectedEditionId(booksQuery.data.content[0].editions[0]?.id ?? null);
    }
  }, [booksQuery.data, selectedBookId]);

  useEffect(() => {
    if (selectedBook) {
      setGenreCodes(selectedBook.genreCodes.join(", "));
      if (!selectedEditionId && selectedBook.editions[0]) setSelectedEditionId(selectedBook.editions[0].id);
    }
  }, [selectedBook, selectedEditionId]);

  useEffect(() => {
    if (selectedEdition) {
      setEditionForm({
        languageCode: selectedEdition.languageCode,
        title: selectedEdition.title,
        description: selectedEdition.description,
        coverUrl: selectedEdition.coverUrl ?? "",
        readingLevel: selectedEdition.readingLevel ?? "",
        pageCount: selectedEdition.pageCount,
        license: selectedEdition.license,
        sourceUrl: selectedEdition.sourceUrl,
        status: selectedEdition.status,
      });
    } else {
      setEditionForm({
        ...initialEdition,
        languageCode: languagesQuery.data?.find((item) => item.enabled)?.code ?? "en",
      });
    }
  }, [selectedEdition, languagesQuery.data]);

  useEffect(() => {
    setPageForm({ ...initialPage, pageNumber: (pagesQuery.data?.length ?? 0) + 1 });
  }, [selectedBookId, selectedEditionId, pagesQuery.data?.length]);

  const refreshBooks = () => Promise.all([
    queryClient.invalidateQueries({ queryKey: ["admin-books"] }),
    queryClient.invalidateQueries({ queryKey: ["admin-book", selectedBookId] }),
  ]);
  const createBookMutation = useMutation({
    mutationFn: () => createAdminBook(),
    onSuccess: async (book) => {
      setSelectedBookId(book.id);
      setSelectedEditionId(null);
      await queryClient.invalidateQueries({ queryKey: ["admin-books"] });
    },
  });
  const updateBookMutation = useMutation({
    mutationFn: () => updateAdminBook(selectedBookId!, genreCodes.split(",").map((code) => code.trim()).filter(Boolean)),
    onSuccess: refreshBooks,
  });
  const editionMutation = useMutation({
    mutationFn: () => selectedEditionId
      ? updateAdminEdition(selectedBookId!, selectedEditionId, editionForm)
      : createAdminEdition(selectedBookId!, editionForm),
    onSuccess: async (edition) => {
      setSelectedEditionId(edition.id);
      await refreshBooks();
    },
  });
  const coverMutation = useMutation({
    mutationFn: (file: File) => uploadAdminCover(selectedBookId!, selectedEditionId!, file),
    onSuccess: refreshBooks,
  });
  const pageMutation = useMutation({
    mutationFn: () => createAdminPage(selectedBookId!, selectedEditionId!, pageForm),
    onSuccess: async () => {
      setPageForm({ ...initialPage, pageNumber: (pagesQuery.data?.length ?? 0) + 2 });
      await queryClient.invalidateQueries({ queryKey: ["admin-pages", selectedBookId, selectedEditionId] });
      await refreshBooks();
    },
  });
  const deletePageMutation = useMutation({
    mutationFn: (pageId: string) => deleteAdminPage(selectedBookId!, selectedEditionId!, pageId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["admin-pages", selectedBookId, selectedEditionId] });
      await refreshBooks();
    },
  });
  const reorderMutation = useMutation({
    mutationFn: (pageIds: string[]) => reorderAdminPages(selectedBookId!, selectedEditionId!, pageIds),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["admin-pages", selectedBookId, selectedEditionId] });
      await refreshBooks();
    },
  });

  function submitEdition(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    editionMutation.mutate();
  }

  function submitPage(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    pageMutation.mutate();
  }

  function selectBook(bookId: string) {
    const book = booksQuery.data?.content.find((item) => item.id === bookId);
    setSelectedBookId(bookId);
    setSelectedEditionId(book?.editions[0]?.id ?? null);
  }

  function movePage(pages: AdminBookPage[], index: number, offset: -1 | 1) {
    const nextIndex = index + offset;
    if (nextIndex < 0 || nextIndex >= pages.length) return;
    const pageIds = pages.map((item) => item.id);
    [pageIds[index], pageIds[nextIndex]] = [pageIds[nextIndex], pageIds[index]];
    reorderMutation.mutate(pageIds);
  }

  const failed = createBookMutation.isError
    || updateBookMutation.isError
    || editionMutation.isError
    || coverMutation.isError
    || pageMutation.isError
    || deletePageMutation.isError
    || reorderMutation.isError;

  return (
    <section className="space-y-6">
      <AdminNavigation />
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold">{t("books.title")}</h1>
          <p className="mt-2 text-slate-600">{t("books.subtitle")}</p>
        </div>
        <button className="rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700" onClick={() => createBookMutation.mutate()} type="button">
          {t("books.createBook")}
        </button>
      </header>

      <div className="grid gap-6 lg:grid-cols-[minmax(15rem,0.8fr)_minmax(0,1.8fr)]">
        <aside className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-1">
            <label className="text-sm font-medium">{t("books.status")}
              <select className={inputClass} value={status} onChange={(event) => { setStatus(event.target.value as EditionStatus | ""); setBookPage(0); }}>
                <option value="">{t("books.allStatuses")}</option>
                <option value="DRAFT">{t("status.DRAFT")}</option>
                <option value="PUBLISHED">{t("status.PUBLISHED")}</option>
              </select>
            </label>
            <label className="text-sm font-medium">{t("books.language")}
              <select className={inputClass} value={language} onChange={(event) => { setLanguage(event.target.value); setBookPage(0); }}>
                <option value="">{t("books.allLanguages")}</option>
                {languagesQuery.data?.map((item) => <option key={item.code} value={item.code}>{item.nameNative}</option>)}
              </select>
            </label>
          </div>
          {booksQuery.isLoading ? <PageState kind="loading" /> : booksQuery.isError ? (
            <PageState kind="error" onRetry={() => void booksQuery.refetch()} />
          ) : !booksQuery.data?.content.length ? (
            <PageState kind="empty" />
          ) : (
            <>
              <ul className="space-y-2">
                {booksQuery.data.content.map((book) => (
                  <li key={book.id}>
                    <button aria-pressed={selectedBookId === book.id} className={`w-full rounded-lg border p-4 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700 ${selectedBookId === book.id ? "border-indigo-500 bg-indigo-50" : "border-slate-200 bg-white"}`} onClick={() => selectBook(book.id)} type="button">
                      <span className="block font-semibold">{book.editions[0]?.title ?? t("books.untitledBook")}</span>
                      <span className="mt-1 block text-sm text-slate-600">{t("books.editionSummary", { count: book.editions.length, languages: book.editions.map((edition) => edition.languageCode).join(", ") || t("books.noLanguages") })}</span>
                      <span className="mt-2 block text-xs text-slate-500">{book.editions.map((edition) => t(`status.${edition.status}`)).join(" · ")}</span>
                    </button>
                  </li>
                ))}
              </ul>
              <div className="flex items-center justify-between gap-2">
                <span className="text-sm text-slate-600">{t("pagination.page", { current: bookPage + 1, total: booksQuery.data.totalPages })}</span>
                <div className="flex gap-2">
                  <button className="rounded border border-slate-300 px-3 py-2 disabled:opacity-50" disabled={booksQuery.data.first} onClick={() => setBookPage((value) => Math.max(0, value - 1))} type="button">{t("pagination.previous")}</button>
                  <button className="rounded border border-slate-300 px-3 py-2 disabled:opacity-50" disabled={booksQuery.data.last} onClick={() => setBookPage((value) => value + 1)} type="button">{t("pagination.next")}</button>
                </div>
              </div>
            </>
          )}
        </aside>

        <div className="space-y-6">
          {failed && <p className="rounded-lg bg-red-50 p-3 text-sm text-red-800" role="alert">{t("states.actionFailed")}</p>}
          {selectedBookId && bookQuery.isLoading ? <PageState kind="loading" /> : selectedBookId && bookQuery.isError ? (
            <PageState kind="error" onRetry={() => void bookQuery.refetch()} />
          ) : selectedBook ? (
            <>
              <form className="rounded-xl border border-slate-200 bg-white p-5" onSubmit={(event) => { event.preventDefault(); updateBookMutation.mutate(); }}>
                <h2 className="text-xl font-semibold">{t("books.bookDetails")}</h2>
                <label className="mt-4 block text-sm font-medium">{t("books.genreCodes")}
                  <input className={inputClass} value={genreCodes} onChange={(event) => setGenreCodes(event.target.value)} />
                </label>
                <button className="mt-3 rounded border border-indigo-700 px-4 py-2 font-semibold text-indigo-800" disabled={updateBookMutation.isPending} type="submit">{t("actions.save")}</button>
              </form>

              <section className="rounded-xl border border-slate-200 bg-white p-5">
                <h2 className="text-xl font-semibold">{t("books.editions")}</h2>
                <div className="mt-3 flex flex-wrap gap-2">
                  {selectedBook.editions.map((edition) => (
                    <button aria-pressed={selectedEditionId === edition.id} className={`rounded border px-3 py-2 text-sm ${selectedEditionId === edition.id ? "border-indigo-600 bg-indigo-50" : "border-slate-300"}`} key={edition.id} onClick={() => setSelectedEditionId(edition.id)} type="button">
                      {edition.languageCode}{String.fromCharCode(183)}{edition.title}
                    </button>
                  ))}
                  <button className="rounded border border-dashed border-slate-400 px-3 py-2 text-sm" onClick={() => setSelectedEditionId(null)} type="button">{t("books.addEdition")}</button>
                </div>
                <form className="mt-5 grid gap-4 sm:grid-cols-2" onSubmit={submitEdition}>
                  <h3 className="text-lg font-semibold sm:col-span-2">{selectedEdition ? t("books.editEdition") : t("books.newEdition")}</h3>
                  <label className="text-sm font-medium">{t("books.language")}
                    <select className={inputClass} value={editionForm.languageCode} onChange={(event) => setEditionForm({ ...editionForm, languageCode: event.target.value })}>
                      {languagesQuery.data?.map((item) => <option disabled={!item.enabled && item.code !== selectedEdition?.languageCode} key={item.code} value={item.code}>{item.nameNative}{item.enabled ? "" : ` (${t("languages.disabled")})`}</option>)}
                    </select>
                  </label>
                  <label className="text-sm font-medium">{t("books.titleLabel")}
                    <input className={inputClass} required value={editionForm.title} onChange={(event) => setEditionForm({ ...editionForm, title: event.target.value })} />
                  </label>
                  <label className="text-sm font-medium">{t("books.readingLevel")}
                    <input className={inputClass} value={editionForm.readingLevel ?? ""} onChange={(event) => setEditionForm({ ...editionForm, readingLevel: event.target.value })} />
                  </label>
                  <label className="text-sm font-medium">{t("books.license")}
                    <input className={inputClass} required value={editionForm.license} onChange={(event) => setEditionForm({ ...editionForm, license: event.target.value })} />
                  </label>
                  <label className="text-sm font-medium">{t("books.sourceUrl")}
                    <input className={inputClass} required value={editionForm.sourceUrl} onChange={(event) => setEditionForm({ ...editionForm, sourceUrl: event.target.value })} />
                  </label>
                  <label className="text-sm font-medium">{t("books.coverUrl")}
                    <input className={inputClass} type="url" value={editionForm.coverUrl ?? ""} onChange={(event) => setEditionForm({ ...editionForm, coverUrl: event.target.value })} />
                  </label>
                  <label className="text-sm font-medium">{t("books.status")}
                    <select className={inputClass} value={editionForm.status} onChange={(event) => setEditionForm({ ...editionForm, status: event.target.value as EditionStatus })}>
                      <option value="DRAFT">{t("status.DRAFT")}</option>
                      <option value="PUBLISHED">{t("status.PUBLISHED")}</option>
                    </select>
                  </label>
                  <label className="text-sm font-medium sm:col-span-2">{t("books.description")}
                    <textarea className={`${inputClass} min-h-24`} value={editionForm.description} onChange={(event) => setEditionForm({ ...editionForm, description: event.target.value })} />
                  </label>
                  <div className="sm:col-span-2">
                    <button className="rounded bg-indigo-700 px-4 py-2 font-semibold text-white disabled:opacity-50" disabled={editionMutation.isPending} type="submit">{editionMutation.isPending ? t("actions.saving") : t("actions.saveEdition")}</button>
                  </div>
                </form>

                {selectedEdition && (
                  <div className="mt-5 border-t border-slate-200 pt-5">
                    <h3 className="font-semibold">{t("books.cover")}</h3>
                    {selectedEdition.coverUrl && <img alt={t("books.coverAlt", { title: selectedEdition.title })} className="mt-3 max-h-40 rounded object-contain" src={selectedEdition.coverUrl} />}
                    {import.meta.env.VITE_COVER_UPLOAD_ENABLED === "true" && (
                      <label className="mt-3 block text-sm font-medium">{t("books.uploadCover")}
                        <input accept="image/png,image/jpeg,image/webp" className="mt-1 block w-full rounded-md border border-slate-300 p-2" onChange={(event) => { const file = event.currentTarget.files?.[0]; if (file) coverMutation.mutate(file); }} type="file" />
                      </label>
                    )}
                    {coverMutation.isError && <p className="mt-2 text-sm text-red-700" role="alert">{t("books.coverFailed")}</p>}
                  </div>
                )}
              </section>

              {selectedEdition && (
                <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-5">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <h2 className="text-xl font-semibold">{t("books.pages")}</h2>
                      <p className="text-sm text-slate-600">{t("books.pageCount", { count: pagesQuery.data?.length ?? selectedEdition.pageCount })}</p>
                    </div>
                    <button className="rounded border border-indigo-700 px-3 py-2 font-semibold text-indigo-800" onClick={() => setShowImportDialog(true)} type="button">{t("books.importPages")}</button>
                  </div>
                  {pagesQuery.isLoading ? <PageState kind="loading" /> : pagesQuery.isError ? (
                    <PageState kind="error" onRetry={() => void pagesQuery.refetch()} />
                  ) : !pagesQuery.data?.length ? (
                    <p className="rounded bg-slate-50 p-4 text-sm text-slate-600">{t("books.noPages")}</p>
                  ) : (
                    <ol className="space-y-2">
                      {pagesQuery.data.map((page, index) => (
                        <li className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 p-3" key={page.id}>
                          <div>
                            <span className="font-semibold">{t("books.pageNumber", { number: page.pageNumber })}</span>
                            <p className="mt-1 max-w-prose truncate text-sm text-slate-600">{page.textContent || t("books.imageOnly")}</p>
                          </div>
                          <div className="flex gap-2">
                            <button aria-label={t("books.movePageUp", { number: page.pageNumber })} className="rounded border border-slate-300 px-2 py-1 disabled:opacity-50" disabled={index === 0 || reorderMutation.isPending} onClick={() => movePage(pagesQuery.data!, index, -1)} type="button">{String.fromCharCode(8593)}</button>
                            <button aria-label={t("books.movePageDown", { number: page.pageNumber })} className="rounded border border-slate-300 px-2 py-1 disabled:opacity-50" disabled={index === pagesQuery.data!.length - 1 || reorderMutation.isPending} onClick={() => movePage(pagesQuery.data!, index, 1)} type="button">{String.fromCharCode(8595)}</button>
                            <button aria-label={t("books.deletePage", { number: page.pageNumber })} className="rounded border border-red-300 px-2 py-1 text-red-800" disabled={deletePageMutation.isPending} onClick={() => deletePageMutation.mutate(page.id)} type="button">{t("actions.delete")}</button>
                          </div>
                        </li>
                      ))}
                    </ol>
                  )}
                  <form className="grid gap-3 border-t border-slate-200 pt-4 sm:grid-cols-2" onSubmit={submitPage}>
                    <h3 className="text-lg font-semibold sm:col-span-2">{t("books.addPage")}</h3>
                    <label className="text-sm font-medium">{t("books.textContent")}
                      <textarea className={`${inputClass} min-h-24`} value={pageForm.textContent} onChange={(event) => setPageForm({ ...pageForm, textContent: event.target.value })} />
                    </label>
                    <div className="space-y-3">
                      <label className="block text-sm font-medium">{t("books.imageUrl")}
                        <input className={inputClass} value={pageForm.imageUrl ?? ""} onChange={(event) => setPageForm({ ...pageForm, imageUrl: event.target.value })} />
                      </label>
                      <label className="block text-sm font-medium">{t("books.audioUrl")}
                        <input className={inputClass} value={pageForm.audioUrl ?? ""} onChange={(event) => setPageForm({ ...pageForm, audioUrl: event.target.value })} />
                      </label>
                    </div>
                    <div className="sm:col-span-2">
                      <button className="rounded bg-indigo-700 px-4 py-2 font-semibold text-white disabled:opacity-50" disabled={pageMutation.isPending} type="submit">{t("books.addPage")}</button>
                    </div>
                  </form>
                </section>
              )}
            </>
          ) : (
            <p className="rounded-xl border border-slate-200 bg-white p-6 text-slate-600">{t("books.selectBook")}</p>
          )}
        </div>
      </div>

      {showImportDialog && selectedBookId && selectedEditionId && (
        <ImportPagesDialog
          bookId={selectedBookId}
          editionId={selectedEditionId}
          onClose={() => setShowImportDialog(false)}
          onImported={() => {
            void queryClient.invalidateQueries({ queryKey: ["admin-books"] });
            void queryClient.invalidateQueries({ queryKey: ["admin-book", selectedBookId] });
          }}
        />
      )}
    </section>
  );
}
