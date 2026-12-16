"use client";

import { useSyncExternalStore } from "react";

/**
 * Aparência: tema (claro, escuro ou o do aparelho) e qual ícone usar ao adicionar o app à tela inicial.
 * Fica só no aparelho (localStorage). O tema vale na hora; o ícone só vale para a próxima vez que ela
 * adicionar o app à tela inicial, porque o sistema lê o ícone no momento de instalar.
 */
export type Tema = "claro" | "escuro" | "sistema";
export type IconeApp = "claro" | "escuro";

const CHAVE_TEMA = "vestiarium.tema";
const CHAVE_ICONE = "vestiarium.icone";
const COR_DA_BARRA = { claro: "#3f0714", escuro: "#0c0305" } as const;

/** Roda no <head>, antes da pintura, para a tela não piscar clara antes de ficar escura. */
export const SCRIPT_TEMA = `(function(){try{var t=localStorage.getItem('${CHAVE_TEMA}')||'sistema';var e=t==='escuro'||(t==='sistema'&&matchMedia('(prefers-color-scheme: dark)').matches);if(e)document.documentElement.classList.add('dark')}catch(_){}})()`;

function ler<T extends string>(chave: string, validos: readonly T[], padrao: T): T {
  try {
    const v = localStorage.getItem(chave);
    return validos.includes(v as T) ? (v as T) : padrao;
  } catch {
    return padrao;
  }
}

const EVENTO = "vestiarium:aparencia";

function assinar(aviso: () => void) {
  window.addEventListener(EVENTO, aviso);
  window.addEventListener("storage", aviso); // outra aba mudou
  return () => {
    window.removeEventListener(EVENTO, aviso);
    window.removeEventListener("storage", aviso);
  };
}

export const lerTema = (): Tema => ler(CHAVE_TEMA, ["claro", "escuro", "sistema"], "sistema");
export const lerIcone = (): IconeApp => ler(CHAVE_ICONE, ["claro", "escuro"], "claro");

export function temaEfetivo(tema: Tema): "claro" | "escuro" {
  if (tema !== "sistema") return tema;
  return window.matchMedia("(prefers-color-scheme: dark)").matches ? "escuro" : "claro";
}

export function aplicarTema(tema: Tema) {
  const efetivo = temaEfetivo(tema);
  document.documentElement.classList.toggle("dark", efetivo === "escuro");
  document.querySelectorAll('meta[name="theme-color"]').forEach((m) => m.setAttribute("content", COR_DA_BARRA[efetivo]));
}

export function salvarTema(tema: Tema) {
  try {
    localStorage.setItem(CHAVE_TEMA, tema);
  } catch {
    /* modo privado: vale só nesta visita */
  }
  aplicarTema(tema);
  window.dispatchEvent(new Event(EVENTO));
}

/** Aponta manifest, ícone da aba e ícone da tela inicial (iPhone) para a arte escolhida. */
export function aplicarIcone(icone: IconeApp) {
  const escuro = icone === "escuro";
  document.querySelectorAll<HTMLLinkElement>('link[rel="manifest"]').forEach((l) => {
    l.href = escuro ? "/manifest.webmanifest?i=escuro" : "/manifest.webmanifest";
  });
  document.querySelectorAll<HTMLLinkElement>('link[rel~="apple-touch-icon"]').forEach((l) => {
    l.href = `/icones/${icone}/apple-180.png`;
  });
  document.querySelectorAll<HTMLLinkElement>('link[rel~="icon"]').forEach((l) => {
    l.href = escuro ? "/icones/escuro/icon-192.png" : "/favicon.ico";
    l.type = escuro ? "image/png" : "image/x-icon";
  });
}

export function salvarIcone(icone: IconeApp) {
  try {
    localStorage.setItem(CHAVE_ICONE, icone);
  } catch {
    /* modo privado */
  }
  aplicarIcone(icone);
  window.dispatchEvent(new Event(EVENTO));
}

export const useTema = () => useSyncExternalStore(assinar, lerTema, () => "sistema" as Tema);
export const useIcone = () => useSyncExternalStore(assinar, lerIcone, () => "claro" as IconeApp);
