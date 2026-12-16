"use client";

import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef } from "react";
import { api } from "@/lib/api";

/** O pedaço da biblioteca do Google (Google Identity Services) que o app usa. */
interface GoogleId {
  initialize: (cfg: { client_id: string; callback: (r: { credential: string }) => void; ux_mode?: string }) => void;
  renderButton: (el: HTMLElement, opcoes: Record<string, unknown>) => void;
}
declare global {
  interface Window {
    google?: { accounts: { id: GoogleId } };
  }
}

const SCRIPT = "https://accounts.google.com/gsi/client";
let carregando: Promise<void> | null = null;

function carregarBiblioteca(): Promise<void> {
  if (window.google?.accounts?.id) return Promise.resolve();
  carregando ??= new Promise<void>((ok, falha) => {
    const s = document.createElement("script");
    s.src = SCRIPT;
    s.async = true;
    s.onload = () => ok();
    s.onerror = () => {
      carregando = null; // tenta de novo na próxima vez
      falha(new Error("Não consegui carregar o login do Google"));
    };
    document.head.appendChild(s);
  });
  return carregando;
}

/**
 * Botão "Continuar com Google". Só aparece se o servidor tiver o ID do cliente configurado e se a biblioteca
 * do Google carregar; senão some em silêncio e o login por e-mail e senha continua valendo.
 */
export function BotaoGoogle({ aoReceber }: { aoReceber: (credential: string) => void }) {
  const config = useQuery({
    queryKey: ["google-config"],
    queryFn: () => api<{ clientId: string | null }>("/auth/google/config", { semToken: true }),
    staleTime: 10 * 60_000,
    retry: false,
  });
  const clientId = config.data?.clientId ?? null;
  const alvo = useRef<HTMLDivElement>(null);
  const receber = useRef(aoReceber);
  useEffect(() => {
    receber.current = aoReceber;
  }, [aoReceber]);

  useEffect(() => {
    const el = alvo.current;
    if (!clientId || !el) return;
    let vivo = true;
    carregarBiblioteca().then(
      () => {
        if (!vivo || !window.google) return;
        window.google.accounts.id.initialize({ client_id: clientId, callback: (r) => receber.current(r.credential) });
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
      vivo = false;
    };
  }, [clientId]);

  if (!clientId) return null;
  return (
    <>
      <div className="flex items-center gap-3 text-xs text-tinta/45" aria-hidden>
        <span className="h-px flex-1 bg-linha" />
        ou
        <span className="h-px flex-1 bg-linha" />
      </div>
      <div ref={alvo} className="flex min-h-11 justify-center" />
    </>
  );
}
