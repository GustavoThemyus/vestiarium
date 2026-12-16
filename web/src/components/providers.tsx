"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useEffect, useState, useSyncExternalStore } from "react";
import { ApiError, getSlowServer, subscribeSlowServer } from "@/lib/api";
import { applyIcon, applyTheme, readIcon, readTheme } from "@/lib/appearance";
import { useT } from "@/lib/i18n";

function ServerNotice() {
  const t = useT();
  const slow = useSyncExternalStore(subscribeSlowServer, getSlowServer, () => false);
  if (!slow) return null;
  return (
    <div
      role="status"
      className="fixed inset-x-0 top-0 z-50 bg-wine px-4 pb-2 pt-[calc(0.5rem+env(safe-area-inset-top))] text-center text-sm text-on-wine"
    >
      {t("Acordando o servidor… a primeira abertura do dia pode levar até 30 segundos.")}
    </div>
  );
}

export function Providers({ children }: { children: React.ReactNode }) {
  const [client] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            staleTime: 30_000,
            // a rule error (4xx) does not get better by retrying
            retry: (n, error) => !(error instanceof ApiError && error.status >= 400 && error.status < 500) && n < 2,
          },
        },
      }),
  );

  // Reapplies the saved appearance: icon on the <head> links and, on the "system" theme, follows the device.
  useEffect(() => {
    applyIcon(readIcon());
    applyTheme(readTheme());
    const systemDark = window.matchMedia("(prefers-color-scheme: dark)");
    const follow = () => readTheme() === "sistema" && applyTheme("sistema");
    systemDark.addEventListener("change", follow);
    return () => systemDark.removeEventListener("change", follow);
  }, []);

  useEffect(() => {
    if (process.env.NODE_ENV === "production" && "serviceWorker" in navigator) {
      navigator.serviceWorker.register("/sw.js").catch(() => {});
    }
  }, []);

  return (
    <QueryClientProvider client={client}>
      <ServerNotice />
      {children}
    </QueryClientProvider>
  );
}
