import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";

type BadgeToastContextValue = (codes: string[]) => void;

const BadgeToastContext = createContext<BadgeToastContextValue | null>(null);

export function BadgeToastProvider({ children }: { children: ReactNode }) {
  const { t } = useTranslation("quiz");
  const queryClient = useQueryClient();
  const [codes, setCodes] = useState<string[]>([]);
  const showBadges = useCallback<BadgeToastContextValue>((earnedCodes) => {
    const newCodes = [...new Set(earnedCodes)].filter(Boolean);
    if (newCodes.length === 0) return;
    setCodes((current) => [...current, ...newCodes]);
    void queryClient.invalidateQueries({ queryKey: ["student-badges"] });
  }, [queryClient]);

  useEffect(() => {
    if (codes.length === 0) return;
    const timeout = window.setTimeout(() => setCodes([]), 4500);
    return () => window.clearTimeout(timeout);
  }, [codes]);

  return (
    <BadgeToastContext.Provider value={showBadges}>
      {children}
      {codes.length > 0 && (
        <div
          aria-atomic="false"
          aria-live="polite"
          className="fixed end-4 top-4 z-50 flex max-w-sm flex-col gap-2"
          role="status"
        >
          {codes.map((code, index) => (
            <div className="badge-toast rounded-xl bg-indigo-950 px-5 py-4 text-white shadow-xl" key={`${code}-${index}`}>
              <p className="text-sm font-medium">{t("badges.earnedToast")}</p>
              <p className="mt-1 text-lg font-bold">{t(`badges.catalog.${code}.name`)}</p>
            </div>
          ))}
        </div>
      )}
    </BadgeToastContext.Provider>
  );
}

export function useBadgeToast(): BadgeToastContextValue {
  const context = useContext(BadgeToastContext);
  if (!context) throw new Error("useBadgeToast must be used within BadgeToastProvider");
  return context;
}
