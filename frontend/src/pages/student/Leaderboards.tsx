import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getStudentLeaderboards, getTeacherLeaderboard, setTeacherLeaderboardEnabled } from "../../api/gamificationApi";
import { PageState } from "../../components/PageState";

export default function LeaderboardsPage() {
  const { classId } = useParams<{ classId: string }>();
  const { t } = useTranslation("quiz");
  const queryClient = useQueryClient();
  const [notice, setNotice] = useState<"updated" | "error" | null>(null);
  const isTeacher = Boolean(classId);
  const studentQuery = useQuery({
    queryKey: ["student-leaderboards"],
    queryFn: getStudentLeaderboards,
    enabled: !isTeacher,
  });
  const teacherQuery = useQuery({
    queryKey: ["teacher-leaderboard", classId],
    queryFn: () => getTeacherLeaderboard(classId!),
    enabled: isTeacher,
  });
  const currentQuery = isTeacher ? teacherQuery : studentQuery;
  const leaderboardMutation = useMutation({
    mutationFn: (enabled: boolean) => setTeacherLeaderboardEnabled(classId!, enabled),
    onSuccess: async () => {
      setNotice("updated");
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["teacher-leaderboard", classId] }),
        queryClient.invalidateQueries({ queryKey: ["student-leaderboards"] }),
      ]);
    },
    onError: () => setNotice("error"),
  });

  if (currentQuery.isPending) return <PageState kind="loading" />;
  if (currentQuery.isError) {
    return <PageState kind="error" onRetry={() => void currentQuery.refetch()} />;
  }

  const leaderboards = isTeacher
    ? teacherQuery.data ? [teacherQuery.data] : []
    : studentQuery.data?.classes ?? [];

  return (
    <section>
      <header className="mb-6">
        <h1 className="text-3xl font-bold">{t("leaderboard.title")}</h1>
        <p className="mt-2 text-slate-600">{t("leaderboard.description")}</p>
        {!isTeacher && <p className="mt-2 text-sm text-slate-600">{t("leaderboard.privacy")}</p>}
      </header>
      {leaderboards.length === 0 ? (
        <p className="rounded-xl border border-dashed border-slate-300 p-8 text-center text-slate-600">
          {isTeacher ? t("leaderboard.empty") : t("leaderboard.notOptedIn")}
        </p>
      ) : (
        <div className="space-y-6">
          {leaderboards.map((leaderboard) => (
            <section className="overflow-hidden rounded-xl border border-slate-200 bg-white" key={leaderboard.classId}>
              <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-200 p-5">
                <h2 className="text-xl font-semibold">{leaderboard.className}</h2>
                {isTeacher && (
                  <button
                    className="rounded-md bg-indigo-700 px-4 py-2 font-semibold text-white hover:bg-indigo-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700 disabled:opacity-50"
                    disabled={leaderboardMutation.isPending}
                    onClick={() => {
                      setNotice(null);
                      leaderboardMutation.mutate(!leaderboard.enabled);
                    }}
                    type="button"
                  >
                    {leaderboardMutation.isPending
                      ? t("leaderboard.saving")
                      : t(leaderboard.enabled ? "leaderboard.disable" : "leaderboard.enable")}
                  </button>
                )}
              </header>
              {isTeacher && !leaderboard.enabled ? (
                <p className="p-5 text-slate-600">{t("leaderboard.disabled")}</p>
              ) : leaderboard.entries.length === 0 ? (
                <p className="p-5 text-slate-600">{t("leaderboard.empty")}</p>
              ) : (
                <ol className="divide-y divide-slate-200">
                  {leaderboard.entries.map((entry) => (
                    <li className="flex items-center justify-between gap-4 p-4" key={entry.studentId}>
                      <span className="font-medium">{t("leaderboard.rankedName", { rank: entry.rank, name: entry.firstName })}</span>
                      <span className="text-sm text-slate-600">{t("leaderboard.points", { count: entry.points })}</span>
                    </li>
                  ))}
                </ol>
              )}
            </section>
          ))}
        </div>
      )}
      {notice && (
        <p className={`mt-4 text-sm ${notice === "error" ? "text-red-700" : "text-emerald-800"}`} role={notice === "error" ? "alert" : "status"}>
          {t(notice === "error" ? "leaderboard.updateFailed" : "leaderboard.updated")}
        </p>
      )}
    </section>
  );
}
