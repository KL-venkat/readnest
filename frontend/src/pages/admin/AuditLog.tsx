import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { getAdminAuditLog } from "../../api/adminApi";
import { AdminNavigation } from "../../components/AdminNavigation";
import { PageState } from "../../components/PageState";

const inputClass = "mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700";

export default function AdminAuditLog() {
  const { t, i18n } = useTranslation("admin");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const auditQuery = useQuery({
    queryKey: ["admin-audit-log", search, page],
    queryFn: () => getAdminAuditLog(search.trim(), page, 25),
  });

  return (
    <section className="space-y-6">
      <AdminNavigation />
      <header>
        <h1 className="text-3xl font-bold">{t("audit.title")}</h1>
        <p className="mt-2 text-slate-600">{t("audit.subtitle")}</p>
      </header>
      <label className="block max-w-xl text-sm font-medium">{t("audit.search")}
        <input className={inputClass} type="search" value={search} onChange={(event) => { setSearch(event.target.value); setPage(0); }} />
      </label>
      {auditQuery.isLoading ? <PageState kind="loading" /> : auditQuery.isError ? (
        <PageState kind="error" onRetry={() => void auditQuery.refetch()} />
      ) : !auditQuery.data?.content.length ? (
        <PageState kind="empty" />
      ) : (
        <>
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="min-w-full divide-y divide-slate-200 text-start text-sm">
              <thead className="bg-slate-50 text-slate-700">
                <tr>
                  <th className="px-4 py-3 text-start">{t("audit.when")}</th>
                  <th className="px-4 py-3 text-start">{t("audit.who")}</th>
                  <th className="px-4 py-3 text-start">{t("audit.action")}</th>
                  <th className="px-4 py-3 text-start">{t("audit.resource")}</th>
                  <th className="px-4 py-3 text-start">{t("audit.details")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {auditQuery.data.content.map((entry) => (
                  <tr key={entry.id}>
                    <td className="whitespace-nowrap px-4 py-3">{new Intl.DateTimeFormat(i18n.language, { dateStyle: "medium", timeStyle: "short" }).format(new Date(entry.createdAt))}</td>
                    <td className="px-4 py-3">{entry.actorEmail}</td>
                    <td className="px-4 py-3 font-medium">{entry.action}</td>
                    <td className="px-4 py-3">{entry.resourceType}{entry.resourceId ? ` · ${entry.resourceId}` : ""}</td>
                    <td className="max-w-md px-4 py-3">
                      <pre className="whitespace-pre-wrap break-words font-sans text-xs">{JSON.stringify(entry.details, null, 2)}</pre>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex items-center justify-between gap-4">
            <span className="text-sm text-slate-600">{t("pagination.page", { current: page + 1, total: auditQuery.data.totalPages })}</span>
            <div className="flex gap-2">
              <button className="rounded border border-slate-300 px-3 py-2 disabled:opacity-50" disabled={auditQuery.data.first} onClick={() => setPage((value) => Math.max(0, value - 1))} type="button">{t("pagination.previous")}</button>
              <button className="rounded border border-slate-300 px-3 py-2 disabled:opacity-50" disabled={auditQuery.data.last} onClick={() => setPage((value) => value + 1)} type="button">{t("pagination.next")}</button>
            </div>
          </div>
        </>
      )}
    </section>
  );
}
