import { useTranslation } from "react-i18next";

export function PageState({
  kind,
  onRetry,
}: {
  kind: "loading" | "error" | "empty";
  onRetry?: () => void;
}) {
  const { t } = useTranslation("common");
  const title = kind === "loading" ? t("loading") : kind === "error" ? t("errorTitle") : t("emptyTitle");
  const message = kind === "loading" ? t("loadingMessage") : kind === "error" ? t("errorMessage") : t("emptyMessage");

  return (
    <section className="rounded-xl border border-slate-200 bg-white p-8 text-center" role="status">
      <h2 className="text-lg font-semibold text-slate-900">{title}</h2>
      <p className="mt-2 text-slate-600">{message}</p>
      {kind === "error" && onRetry && (
        <button className="mt-4 font-medium text-indigo-700 underline" onClick={onRetry}>{t("retry")}</button>
      )}
    </section>
  );
}
