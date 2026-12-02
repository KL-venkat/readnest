import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { importAdminPages, previewPageImport } from "../../api/adminApi";
import type { PageImportFormat, PageImportRequest } from "../../api/adminApi";
import type { PageImportResult } from "../../types/api";

interface ImportPagesDialogProps {
  bookId: string;
  editionId: string;
  onClose: () => void;
  onImported: (result: PageImportResult) => void;
}

const textareaClass = "mt-1 min-h-40 w-full rounded-md border border-slate-300 p-3 font-mono text-sm focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700";
const importFormats: PageImportFormat[] = ["CSV", "JSON"];

export default function ImportPagesDialog({
  bookId,
  editionId,
  onClose,
  onImported,
}: ImportPagesDialogProps) {
  const { t } = useTranslation("admin");
  const queryClient = useQueryClient();
  const [format, setFormat] = useState<PageImportFormat>("CSV");
  const [content, setContent] = useState("");
  const [allOrNothing, setAllOrNothing] = useState(true);
  const [confirmReplace, setConfirmReplace] = useState(false);
  const [fileError, setFileError] = useState("");
  const [preview, setPreview] = useState<PageImportResult | null>(null);

  const previewMutation = useMutation({
    mutationFn: (request: PageImportRequest) => previewPageImport(bookId, editionId, request),
    onSuccess: setPreview,
  });
  const importMutation = useMutation({
    mutationFn: (request: PageImportRequest) => importAdminPages(bookId, editionId, request),
    onSuccess: async (result) => {
      setPreview(result);
      onImported(result);
      await queryClient.invalidateQueries({ queryKey: ["admin-pages", bookId, editionId] });
    },
  });

  const request = (): PageImportRequest => ({ format, content, allOrNothing });

  async function loadFile(file?: File) {
    if (!file) return;
    if (file.size > 5_000_000) {
      setFileError(t("import.fileTooLarge"));
      return;
    }
    try {
      setContent(await file.text());
      setFormat(file.name.toLowerCase().endsWith(".json") ? "JSON" : "CSV");
      setPreview(null);
      setFileError("");
    } catch {
      setFileError(t("import.fileReadFailed"));
    }
  }

  const result = importMutation.data ?? preview;

  return (
    <div className="fixed inset-0 z-30 flex items-center justify-center bg-slate-950/50 p-4" role="presentation">
      <section
        aria-labelledby="page-import-heading"
        aria-modal="true"
        className="max-h-[90vh] w-full max-w-3xl space-y-4 overflow-y-auto rounded-xl bg-white p-6 shadow-xl"
        role="dialog"
      >
        <div className="flex items-start justify-between gap-4">
          <div>
            <h2 className="text-2xl font-bold" id="page-import-heading">{t("import.title")}</h2>
            <p className="mt-1 text-sm text-slate-600">{t("import.replacesPages")}</p>
          </div>
          <button aria-label={t("actions.close")} className="rounded px-2 py-1 text-xl focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" onClick={onClose} type="button">{String.fromCharCode(215)}</button>
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <label className="text-sm font-medium">{t("import.format")}
            <select className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" value={format} onChange={(event) => { setFormat(event.target.value as PageImportFormat); setPreview(null); }}>
              {importFormats.map((item) => <option key={item} value={item}>{item}</option>)}
            </select>
          </label>
          <label className="text-sm font-medium">{t("import.file")}
            <input accept=".csv,.json,text/csv,application/json" className="mt-1 block w-full rounded-md border border-slate-300 p-2" onChange={(event) => void loadFile(event.currentTarget.files?.[0])} type="file" />
          </label>
        </div>
        <label className="block text-sm font-medium">{t("import.content")}
          <textarea
            aria-label={t("import.content")}
            className={textareaClass}
            placeholder={format === "CSV" ? t("import.csvExample") : t("import.jsonExample")}
            value={content}
            onChange={(event) => { setContent(event.target.value); setPreview(null); }}
          />
        </label>
        <p className="text-sm text-slate-600">{format === "CSV" ? t("import.csvColumns") : t("import.jsonShape")}</p>
        <label className="flex items-start gap-2 text-sm">
          <input checked={allOrNothing} className="mt-1" onChange={(event) => { setAllOrNothing(event.target.checked); setPreview(null); }} type="checkbox" />
          <span>{t("import.allOrNothing")}</span>
        </label>
        <label className="flex items-start gap-2 text-sm font-medium">
          <input checked={confirmReplace} className="mt-1" onChange={(event) => setConfirmReplace(event.target.checked)} type="checkbox" />
          <span>{t("import.confirmReplace")}</span>
        </label>

        {fileError && <p className="text-sm text-red-700" role="alert">{fileError}</p>}
        {(previewMutation.isError || importMutation.isError) && (
          <p className="text-sm text-red-700" role="alert">{t("states.actionFailed")}</p>
        )}

        {result && (
          <section aria-live="polite" className="rounded-lg border border-slate-200 bg-slate-50 p-4" aria-label={t("import.previewTitle")}>
            <h3 className="font-semibold">{t("import.previewTitle")}</h3>
            <p className="mt-2 text-sm">{t("import.validRows", { count: result.validCount })}</p>
            {result.importedCount > 0 && <p className="mt-1 text-sm text-green-800">{t("import.importedRows", { count: result.importedCount })}</p>}
            {result.errors.length > 0 ? (
              <ul className="mt-2 list-inside list-disc space-y-1 text-sm text-red-800">
                {result.errors.map((error, index) => (
                  <li key={`${error.row}-${error.field}-${index}`}>
                    {t("import.rowError", { row: error.row, field: error.field, message: t(`import.errors.${error.code}`) })}
                  </li>
                ))}
              </ul>
            ) : (
              <p className="mt-2 text-sm text-green-800">{t("import.noErrors")}</p>
            )}
          </section>
        )}

        <div className="flex flex-wrap justify-end gap-3">
          <button className="rounded border border-slate-300 px-4 py-2" onClick={onClose} type="button">{t("actions.cancel")}</button>
          <button
            className="rounded border border-indigo-700 px-4 py-2 font-semibold text-indigo-800 disabled:opacity-50"
            disabled={!content.trim() || previewMutation.isPending}
            onClick={() => previewMutation.mutate(request())}
            type="button"
          >
            {previewMutation.isPending ? t("import.previewing") : t("import.preview")}
          </button>
          <button
            className="rounded bg-indigo-700 px-4 py-2 font-semibold text-white disabled:opacity-50"
            disabled={!preview || preview.validCount === 0 || !confirmReplace || importMutation.isPending || (allOrNothing && preview.errors.length > 0)}
            onClick={() => importMutation.mutate(request())}
            type="button"
          >
            {importMutation.isPending ? t("import.importing") : t("import.import")}
          </button>
        </div>
      </section>
    </div>
  );
}
