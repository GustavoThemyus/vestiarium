"use client";

import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef } from "react";
import { api } from "@/lib/api";

/** O pedaço da biblioteca do Google (Google Identity Services) que o app usa. */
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
      isLoading = null; // tenta de novo na próxima vez
      failure(new Error("Não consegui carregar o login do Google"));
    };
    document.head.appendChild(s);
  });
  return isLoading;
}

/**
 * Botão "Continuar com Google". Só aparece se o servidor tiver o ID do cliente configurado e se a biblioteca
 * do Google carregar; senão some em silêncio e o login por e-mail e senha continua valendo.
 */
export function GoogleButton({ onReceive }: { onReceive: (credential: string) => void }) {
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
          locale: "pt-BR",
          width: Math.min(400, el.clientWidth || 320),
        });
      },
      () => undefined,
    );
    return () => {
      alive = false;
    };
  }, [clientId]);

  if (!clientId) return null;
  return (
    <>
      <div className="flex items-center gap-3 text-xs text-ink/45" aria-hidden>
        <span className="h-px flex-1 bg-line" />
        ou
        <span className="h-px flex-1 bg-line" />
      </div>
      <div ref={target} className="flex min-h-11 justify-center" />
    </>
  );
}
