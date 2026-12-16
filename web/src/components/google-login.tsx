"use client";

import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef } from "react";
import { api } from "@/lib/api";
import { localeOf, useLang, useT } from "@/lib/i18n";

/** The part of Google's library (Google Identity Services) the app uses. */
interface GoogleId {
  initialize: (cfg: { client_id: string; callback: (r: { credential: string }) => void; ux_mode?: string }) => void;
  renderButton: (el: HTMLElement, options: Record<string, unknown>) => void;
}
declare global {
  interface Window {
    google?: { accounts: { id: GoogleId } };
  }
}

const SCRIPT = "https://accounts.google.com/gsi/client";
let isLoading: Promise<void> | null = null;

function loadLibrary(): Promise<void> {
  if (window.google?.accounts?.id) return Promise.resolve();
  isLoading ??= new Promise<void>((ok, failure) => {
    const s = document.createElement("script");
    s.src = SCRIPT;
    s.async = true;
    s.onload = () => ok();
    s.onerror = () => {
      isLoading = null; // try again next time
      failure(new Error("Não consegui carregar o login do Google"));
    };
    document.head.appendChild(s);
  });
  return isLoading;
}

/**
 * "Continue with Google" button. Only shows if the server has the client ID configured and Google's library
 * loads; otherwise it disappears silently and e-mail and password sign-in still works.
 */
export function GoogleButton({ onReceive }: { onReceive: (credential: string) => void }) {
  const t = useT();
  const lang = useLang();
  const config = useQuery({
    queryKey: ["google-config"],
    queryFn: () => api<{ clientId: string | null }>("/auth/google/config", { withoutToken: true }),
    staleTime: 10 * 60_000,
    retry: false,
  });
  const clientId = config.data?.clientId ?? null;
  const target = useRef<HTMLDivElement>(null);
  const receive = useRef(onReceive);
  useEffect(() => {
    receive.current = onReceive;
  }, [onReceive]);

  useEffect(() => {
    const el = target.current;
    if (!clientId || !el) return;
    let alive = true;
    loadLibrary().then(
      () => {
        if (!alive || !window.google) return;
        window.google.accounts.id.initialize({ client_id: clientId, callback: (r) => receive.current(r.credential) });
        window.google.accounts.id.renderButton(el, {
          type: "standard",
          theme: document.documentElement.classList.contains("dark") ? "filled_black" : "outline",
          size: "large",
          shape: "pill",
          text: "continue_with",
          logo_alignment: "left",
          locale: localeOf(lang),
          width: Math.min(400, el.clientWidth || 320),
        });
      },
      () => undefined,
    );
    return () => {
      alive = false;
    };
  }, [clientId, lang]);

  if (!clientId) return null;
  return (
    <>
      <div className="flex items-center gap-3 text-xs text-ink/45" aria-hidden>
        <span className="h-px flex-1 bg-line" />
        {t("ou")}
        <span className="h-px flex-1 bg-line" />
      </div>
      <div ref={target} className="flex min-h-11 justify-center" />
    </>
  );
}
