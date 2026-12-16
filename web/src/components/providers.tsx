"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useEffect, useState, useSyncExternalStore } from "react";
import { ApiError, getServidorLento, subscribeServidorLento } from "@/lib/api";
import { aplicarIcone, aplicarTema, lerIcone, lerTema } from "@/lib/aparencia";

function AvisoServidor() {
  const lento = useSyncExternalStore(subscribeServidorLento, getServidorLento, () => false);
  if (!lento) return null;
  return (
    <div
      role="status"
      className="fixed inset-x-0 top-0 z-50 bg-vinho px-4 pb-2 pt-[calc(0.5rem+env(safe-area-inset-top))] text-center text-sm text-sobre-vinho"
    >
      Acordando o servidor… a primeira abertura do dia pode levar até 30 segundos.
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
            // erro de regra (4xx) nao melhora tentando de novo
            retry: (n, erro) => !(erro instanceof ApiError && erro.status >= 400 && erro.status < 500) && n < 2,
          },
        },
      }),
  );

  // Reaplica a aparência guardada: ícone nos links do <head> e, no tema "sistema", segue o aparelho.
  useEffect(() => {
    aplicarIcone(lerIcone());
    aplicarTema(lerTema());
    const escuroDoSistema = window.matchMedia("(prefers-color-scheme: dark)");
    const seguir = () => lerTema() === "sistema" && aplicarTema("sistema");
    escuroDoSistema.addEventListener("change", seguir);
    return () => escuroDoSistema.removeEventListener("change", seguir);
  }, []);

  useEffect(() => {
    if (process.env.NODE_ENV === "production" && "serviceWorker" in navigator) {
      navigator.serviceWorker.register("/sw.js").catch(() => {});
    }
  }, []);

  return (
    <QueryClientProvider client={client}>
      <AvisoServidor />
      {children}
    </QueryClientProvider>
  );
}
