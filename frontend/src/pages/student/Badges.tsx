import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getStudentBadges } from "../../api/gamificationApi";
import { PageState } from "../../components/PageState";

export default function StudentBadgesPage() {
  const { t, i18n } = useTranslation("quiz");
  const badgesQuery = useQuery({
    queryKey: ["student-badges"],
    queryFn: getStudentBadges,
  });

  if (badgesQuery.isPending) return <PageState kind="loading" />;
  if (badgesQuery.isError) {
    return <PageState kind="error" onRetry={() => void badgesQuery.refetch()} />;
  }

  const { badges, streak } = badgesQuery.data;
  const earnedCount = badges.filter((badge) => badge.earned).length;
  const formatDate = (date: string) => new Intl.DateTimeFormat(i18n.language, { dateStyle: "medium" }).format(new Date(date));

  return (
    <section>
      <header className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold">{t("badges.title")}</h1>
          <p className="mt-2 text-slate-600">{t("badges.description")}</p>
        </div>
        <Link
          className="rounded-md border border-slate-300 px-4 py-2 font-medium hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-700"
          to="/leaderboards"
        >
          {t("leaderboard.title")}
        </Link>
      </header>

      <section aria-labelledby="streak-title" className="mb-6 rounded-2xl bg-indigo-950 p-6 text-white">
        <h2 className="text-lg font-semibold" id="streak-title">{t("badges.streak")}</h2>
        <p className="mt-2 text-3xl font-bold">{t("badges.currentStreak", { count: streak.currentDays })}</p>
        <p className="mt-1 text-indigo-100">{t("badges.longestStreak", { count: streak.longestDays })}</p>
      </section>

      <p className="mb-4 text-sm font-medium text-slate-600">
        {t("badges.progressCount", { earned: earnedCount, total: badges.length })}
      </p>
      {badges.length === 0 ? (
        <p className="rounded-xl border border-dashed border-slate-300 p-8 text-center text-slate-600">{t("badges.empty")}</p>
      ) : (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {badges.map((badge) => (
            <li
              aria-label={`${badge.name}, ${t(badge.earned ? "badges.earned" : "badges.locked")}`}
              className={`rounded-xl border p-5 ${badge.earned ? "border-indigo-200 bg-white" : "border-slate-200 bg-slate-100 text-slate-600"}`}
              key={badge.code}
            >
              <div className="flex items-start justify-between gap-3">
                <h2 className="text-lg font-semibold">{badge.name}</h2>
                <span aria-hidden="true" className="text-2xl">{badge.earned ? "★" : "☆"}</span>
              </div>
              <p className="mt-2 text-sm">{badge.description}</p>
              <p className="mt-4 text-sm font-medium">
                {badge.earned && badge.awardedAt
                  ? t("badges.earnedOn", { date: formatDate(badge.awardedAt) })
                  : t("badges.locked")}
              </p>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
