import { useEffect, useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { LANGUAGES } from "../../i18n";
import { AdminNavigation } from "../../components/AdminNavigation";
import { PageState } from "../../components/PageState";
import { useAuth } from "../../auth/AuthContext";
import {
  createAdminUser,
  getAdminUsers,
  resetAdminUserPassword,
  setAdminUserEnabled,
  setAdminUserRole,
} from "../../api/adminApi";
import type { Role } from "../../types/api";

const roles: Role[] = ["STUDENT", "TEACHER", "ADMIN"];
const inputClass = "mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-start focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700";

export default function AdminUsers() {
  const { t } = useTranslation("admin");
  const { session } = useAuth();
  const queryClient = useQueryClient();
  const [searchInput, setSearchInput] = useState("");
  const [search, setSearch] = useState("");
  const [role, setRole] = useState<Role | "">("");
  const [enabled, setEnabled] = useState<boolean | "">("");
  const [page, setPage] = useState(0);
  const [passwordUserId, setPasswordUserId] = useState<string | null>(null);
  const [newPassword, setNewPassword] = useState("");
  const [createForm, setCreateForm] = useState({
    email: "",
    displayName: "",
    password: "",
    role: "STUDENT" as Role,
    preferredLanguageCode: "en",
  });

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setSearch(searchInput.trim());
      setPage(0);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [searchInput]);

  const usersQuery = useQuery({
    queryKey: ["admin-users", search, role, enabled, page],
    queryFn: () => getAdminUsers({ search, role, enabled, page, size: 10 }),
  });
  const refreshUsers = () => queryClient.invalidateQueries({ queryKey: ["admin-users"] });
  const createMutation = useMutation({
    mutationFn: createAdminUser,
    onSuccess: async () => {
      setCreateForm({ email: "", displayName: "", password: "", role: "STUDENT", preferredLanguageCode: "en" });
      await refreshUsers();
    },
  });
  const enabledMutation = useMutation({
    mutationFn: ({ userId, value }: { userId: string; value: boolean }) => setAdminUserEnabled(userId, value),
    onSuccess: refreshUsers,
  });
  const roleMutation = useMutation({
    mutationFn: ({ userId, value }: { userId: string; value: Role }) => setAdminUserRole(userId, value),
    onSuccess: refreshUsers,
  });
  const passwordMutation = useMutation({
    mutationFn: ({ userId, password }: { userId: string; password: string }) =>
      resetAdminUserPassword(userId, password),
    onSuccess: async () => {
      setPasswordUserId(null);
      setNewPassword("");
      await refreshUsers();
    },
  });

  function submitCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    createMutation.mutate(createForm);
  }

  function submitPassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (passwordUserId) passwordMutation.mutate({ userId: passwordUserId, password: newPassword });
  }

  const actionFailed = createMutation.isError
    || enabledMutation.isError
    || roleMutation.isError
    || passwordMutation.isError;

  return (
    <section className="space-y-6">
      <AdminNavigation />
      <header>
        <h1 className="text-3xl font-bold">{t("users.title")}</h1>
        <p className="mt-2 text-slate-600">{t("users.subtitle")}</p>
      </header>

      <form className="grid gap-4 rounded-xl border border-slate-200 bg-white p-5 sm:grid-cols-2 lg:grid-cols-3" onSubmit={submitCreate}>
        <h2 className="text-xl font-semibold sm:col-span-2 lg:col-span-3">{t("users.createTitle")}</h2>
        <label className="text-sm font-medium">{t("users.displayName")}
          <input className={inputClass} autoComplete="name" required value={createForm.displayName} onChange={(event) => setCreateForm({ ...createForm, displayName: event.target.value })} />
        </label>
        <label className="text-sm font-medium">{t("users.email")}
          <input className={inputClass} autoComplete="email" type="email" required value={createForm.email} onChange={(event) => setCreateForm({ ...createForm, email: event.target.value })} />
        </label>
        <label className="text-sm font-medium">{t("users.temporaryPassword")}
          <input className={inputClass} autoComplete="new-password" type="password" minLength={12} maxLength={72} required value={createForm.password} onChange={(event) => setCreateForm({ ...createForm, password: event.target.value })} />
        </label>
        <label className="text-sm font-medium">{t("users.role")}
          <select className={inputClass} value={createForm.role} onChange={(event) => setCreateForm({ ...createForm, role: event.target.value as Role })}>
            {roles.map((item) => <option key={item} value={item}>{t(`roles.${item}`)}</option>)}
          </select>
        </label>
        <label className="text-sm font-medium">{t("users.language")}
          <select className={inputClass} value={createForm.preferredLanguageCode} onChange={(event) => setCreateForm({ ...createForm, preferredLanguageCode: event.target.value })}>
            {LANGUAGES.map((language) => <option key={language.code} value={language.code}>{language.nativeName}</option>)}
          </select>
        </label>
        <div className="flex items-end">
          <button className="rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-60" disabled={createMutation.isPending} type="submit">
            {createMutation.isPending ? t("users.creating") : t("users.create")}
          </button>
        </div>
      </form>

      <section aria-labelledby="admin-users-list-heading" className="space-y-4">
        <h2 className="text-xl font-semibold" id="admin-users-list-heading">{t("users.listTitle")}</h2>
        <div className="grid gap-4 sm:grid-cols-3">
          <label className="text-sm font-medium">{t("users.search")}
            <input className={inputClass} type="search" value={searchInput} onChange={(event) => setSearchInput(event.target.value)} />
          </label>
          <label className="text-sm font-medium">{t("users.role")}
            <select className={inputClass} value={role} onChange={(event) => { setRole(event.target.value as Role | ""); setPage(0); }}>
              <option value="">{t("users.allRoles")}</option>
              {roles.map((item) => <option key={item} value={item}>{t(`roles.${item}`)}</option>)}
            </select>
          </label>
          <label className="text-sm font-medium">{t("users.status")}
            <select className={inputClass} value={enabled === "" ? "" : String(enabled)} onChange={(event) => { setEnabled(event.target.value === "" ? "" : event.target.value === "true"); setPage(0); }}>
              <option value="">{t("users.allStatuses")}</option>
              <option value="true">{t("users.active")}</option>
              <option value="false">{t("users.inactive")}</option>
            </select>
          </label>
        </div>
        {actionFailed && <p className="text-sm text-red-700" role="alert">{t("states.actionFailed")}</p>}
        {usersQuery.isLoading ? <PageState kind="loading" /> : usersQuery.isError ? (
          <PageState kind="error" onRetry={() => void usersQuery.refetch()} />
        ) : !usersQuery.data?.content.length ? (
          <PageState kind="empty" />
        ) : (
          <>
            <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
              <table className="min-w-full divide-y divide-slate-200 text-start text-sm">
                <thead className="bg-slate-50 text-slate-700">
                  <tr>
                    <th className="px-4 py-3 text-start">{t("users.displayName")}</th>
                    <th className="px-4 py-3 text-start">{t("users.email")}</th>
                    <th className="px-4 py-3 text-start">{t("users.role")}</th>
                    <th className="px-4 py-3 text-start">{t("users.status")}</th>
                    <th className="px-4 py-3 text-start">{t("users.actions")}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {usersQuery.data.content.map((user) => {
                    const isSelf = user.id === session?.user.id;
                    return (
                      <tr key={user.id}>
                        <td className="px-4 py-3">{user.displayName}</td>
                        <td className="px-4 py-3">{user.email}</td>
                        <td className="px-4 py-3">
                          <label className="sr-only" htmlFor={`role-${user.id}`}>{t("users.changeRole", { name: user.displayName })}</label>
                          <select id={`role-${user.id}`} className="rounded border border-slate-300 px-2 py-1 focus-visible:outline focus-visible:outline-2 focus-visible:outline-indigo-700" value={user.role} disabled={isSelf || roleMutation.isPending} onChange={(event) => roleMutation.mutate({ userId: user.id, value: event.target.value as Role })}>
                            {roles.map((item) => <option key={item} value={item}>{t(`roles.${item}`)}</option>)}
                          </select>
                        </td>
                        <td className="px-4 py-3">{user.enabled ? t("users.active") : t("users.inactive")}</td>
                        <td className="px-4 py-3">
                          <div className="flex flex-wrap gap-2">
                            <button className="rounded border border-slate-300 px-2 py-1 text-indigo-800 hover:bg-slate-50 disabled:opacity-50" disabled={isSelf || enabledMutation.isPending} onClick={() => enabledMutation.mutate({ userId: user.id, value: !user.enabled })} type="button">
                              {user.enabled ? t("users.deactivate") : t("users.reactivate")}
                            </button>
                            <button className="rounded border border-slate-300 px-2 py-1 text-indigo-800 hover:bg-slate-50" onClick={() => { setPasswordUserId(user.id); setNewPassword(""); }} type="button">
                              {t("users.resetPassword")}
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
            <div className="flex items-center justify-between gap-4">
              <span className="text-sm text-slate-600">{t("pagination.page", { current: page + 1, total: usersQuery.data.totalPages })}</span>
              <div className="flex gap-2">
                <button className="rounded border border-slate-300 px-3 py-2 disabled:opacity-50" disabled={usersQuery.data.first} onClick={() => setPage((value) => Math.max(0, value - 1))} type="button">{t("pagination.previous")}</button>
                <button className="rounded border border-slate-300 px-3 py-2 disabled:opacity-50" disabled={usersQuery.data.last} onClick={() => setPage((value) => value + 1)} type="button">{t("pagination.next")}</button>
              </div>
            </div>
          </>
        )}
      </section>

      {passwordUserId && (
        <div className="fixed inset-0 z-20 flex items-center justify-center bg-slate-950/50 p-4" role="presentation">
          <form aria-labelledby="password-reset-heading" className="w-full max-w-md space-y-4 rounded-xl bg-white p-6 shadow-xl" onSubmit={submitPassword} role="dialog" aria-modal="true">
            <h2 className="text-xl font-semibold" id="password-reset-heading">{t("users.resetPassword")}</h2>
            <label className="block text-sm font-medium">{t("users.newPassword")}
              <input className={inputClass} autoComplete="new-password" type="password" minLength={12} maxLength={72} required value={newPassword} onChange={(event) => setNewPassword(event.target.value)} />
            </label>
            <div className="flex justify-end gap-3">
              <button className="rounded border border-slate-300 px-4 py-2" onClick={() => setPasswordUserId(null)} type="button">{t("actions.cancel")}</button>
              <button className="rounded bg-indigo-700 px-4 py-2 font-semibold text-white disabled:opacity-60" disabled={passwordMutation.isPending} type="submit">{t("users.savePassword")}</button>
            </div>
          </form>
        </div>
      )}
    </section>
  );
}
