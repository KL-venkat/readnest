import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { AdminNavigation } from "../../components/AdminNavigation";
import { PageState } from "../../components/PageState";
import { getAdminLanguages, updateAdminLanguage } from "../../api/adminApi";

export default function AdminLanguages() {
  const { t } = useTranslation("admin");
  const queryClient = useQueryClient();
  const languagesQuery = useQuery({ queryKey: ["admin-languages"], queryFn: getAdminLanguages });
  const updateMutation = useMutation({
    mutationFn: ({ code, enabled, direction }: { code: string; enabled: boolean; direction: "LTR" | "RTL" }) =>
      updateAdminLanguage(code, enabled, direction),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["admin-languages"] }),
  });

  return (
    <section className="space-y-6">
      <AdminNavigation />
      <header>
        <h1 className="text-3xl font-bold">{t("languages.title")}</h1>
        <p className="mt-2 text-slate-600">{t("languages.subtitle")}</p>
      </header>
      {updateMutation.isError && <p className="text-sm text-red-700" role="alert">{t("states.actionFailed")}</p>}
      {languagesQuery.isLoading ? <PageState kind="loading" /> : languagesQuery.isError ? (
        <PageState kind="error" onRetry={() => void languagesQuery.refetch()} />
      ) : !languagesQuery.data?.length ? (
        <PageState kind="empty" />
      ) : (
        <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-start">
            <thead className="bg-slate-50 text-sm text-slate-700">
              <tr>
                <th className="px-4 py-3 text-start">{t("languages.code")}</th>
                <th className="px-4 py-3 text-start">{t("languages.name")}</th>
                <th className="px-4 py-3 text-start">{t("languages.direction")}</th>
                <th className="px-4 py-3 text-start">{t("languages.status")}</th>
                <th className="px-4 py-3 text-start">{t("users.actions")}</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {languagesQuery.data.map((language) => (
                <tr key={language.code}>
                  <td className="px-4 py-3 font-mono text-sm">{language.code}</td>
                  <td className="px-4 py-3">{language.nameNative}<span className="ms-2 text-sm text-slate-500">{language.nameEnglish}</span></td>
                  <td className="px-4 py-3">
                    <label className="sr-only" htmlFor={`direction-${language.code}`}>{t("languages.setDirection", { language: language.nameEnglish })}</label>
                    <select
                      className="rounded border border-slate-300 px-2 py-1 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700"
                      disabled={updateMutation.isPending}
                      id={`direction-${language.code}`}
                      value={language.direction}
                      onChange={(event) => updateMutation.mutate({
                        code: language.code,
                        enabled: language.enabled,
                        direction: event.target.value as "LTR" | "RTL",
                      })}
                    >
                      <option value="LTR">{t("languages.ltr")}</option>
                      <option value="RTL">{t("languages.rtl")}</option>
                    </select>
                  </td>
                  <td className="px-4 py-3">{language.enabled ? t("languages.enabled") : t("languages.disabled")}</td>
                  <td className="px-4 py-3">
                    <button
                      className="rounded border border-indigo-700 px-3 py-1 text-sm font-medium text-indigo-800 disabled:opacity-50"
                      disabled={updateMutation.isPending}
                      onClick={() => updateMutation.mutate({
                        code: language.code,
                        enabled: !language.enabled,
                        direction: language.direction as "LTR" | "RTL",
                      })}
                      type="button"
                    >
                      {language.enabled ? t("languages.disable") : t("languages.enable")}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
