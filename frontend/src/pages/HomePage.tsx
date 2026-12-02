import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { useAuth } from "../auth/AuthContext";

export function HomePage() {
  const { t } = useTranslation("common");
  const { session } = useAuth();

  return (
    <section className="rounded-2xl bg-indigo-50 px-6 py-12 text-start sm:px-10 sm:py-16">
      <p className="text-sm font-semibold uppercase tracking-wide text-indigo-700">{t("brand")}</p>
      <h1 className="mt-3 max-w-2xl text-4xl font-bold tracking-tight text-slate-950 sm:text-5xl">{t("tagline")}</h1>
      <Link
        className="mt-8 inline-flex rounded-md bg-indigo-700 px-5 py-3 font-semibold text-white hover:bg-indigo-800"
        to={session ? "/library" : "/register"}
      >
        {session ? t("nav.library") : t("nav.register")}
      </Link>
    </section>
  );
}
