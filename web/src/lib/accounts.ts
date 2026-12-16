"use client";

import { useMemo, useSyncExternalStore } from "react";

/**
 * Contas que entraram neste aparelho. Ficam só no localStorage deste navegador (como o token já ficava):
 * a lista alimenta a tela "Escolha uma conta" e guarda o token de cada uma para entrar com um toque.
 */
export interface SavedAccount {
  id: number;
  name: string;
  email: string;
  photoUrl: string | null;
  /** null = a pessoa saiu da conta: precisa digitar a senha de novo. */
  token: string | null;
}

const ACCOUNTS_KEY = "vestiarium.contas";
const ACTIVITY_KEY = "vestiarium.atividade";
/** Depois de tanto tempo sem usar, ao voltar para o app aparece a escolha de conta. */
export const AWAY_MS = 20 * 60 * 1000;

export function readAccounts(): SavedAccount[] {
  try {
    const list = JSON.parse(localStorage.getItem(ACCOUNTS_KEY) ?? "[]");
    return Array.isArray(list) ? list : [];
  } catch {
    return [];
  }
}

const CHANGE_EVENT = "vestiarium:contas";

function save(accounts: SavedAccount[]) {
  localStorage.setItem(ACCOUNTS_KEY, JSON.stringify(accounts));
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

function subscribe(notice: () => void) {
  window.addEventListener(CHANGE_EVENT, notice);
  window.addEventListener("storage", notice);
  return () => {
    window.removeEventListener(CHANGE_EVENT, notice);
    window.removeEventListener("storage", notice);
  };
}

/** A lista de contas do aparelho, sempre atual. null = ainda nao hidratou no navegador. */
export function useSavedAccounts(): SavedAccount[] | null {
  const raw = useSyncExternalStore(
    subscribe,
    () => localStorage.getItem(ACCOUNTS_KEY) ?? "[]",
    () => null,
  );
  return useMemo(() => {
    if (raw === null) return null;
    try {
      const list = JSON.parse(raw);
      return Array.isArray(list) ? (list as SavedAccount[]) : [];
    } catch {
      return [];
    }
  }, [raw]);
}

export function registerAccount(values: Omit<SavedAccount, "token">, token: string) {
  const rest = readAccounts().filter((c) => c.id !== values.id);
  // a conta ativa vai para o topo; as outras mantem a ordem
  save([{ ...values, token }, ...rest]);
}

/** Sair da conta: ela continua na lista, mas sem o token. */
export function signOut(id: number) {
  save(readAccounts().map((c) => (c.id === id ? { ...c, token: null } : c)));
}

export function forgetAccount(id: number) {
  save(readAccounts().filter((c) => c.id !== id));
}

export function hasAccounts(): boolean {
  return readAccounts().length > 0;
}

/** O token e um JWT: o vencimento (`exp`, em segundos) fica no meio. Vale se faltar mais de 1 minuto. */
export function isTokenValid(token: string | null): boolean {
  if (!token) return false;
  try {
    const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
    return typeof payload.exp === "number" && payload.exp * 1000 - Date.now() > 60_000;
  } catch {
    return false;
  }
}

export function markActivity() {
  localStorage.setItem(ACTIVITY_KEY, String(Date.now()));
}

/** Há quanto tempo (ms) o app não é usado; null se nunca foi medido. */
export function idleDuration(): number | null {
  const v = Number(localStorage.getItem(ACTIVITY_KEY));
  return v > 0 ? Date.now() - v : null;
}

/** Só aceita caminho interno, para o `voltar` da URL não virar redirecionamento para outro site. */
export function safePath(value: string | null, standard = "/pieces"): string {
  return value && value.startsWith("/") && !value.startsWith("//") ? value : standard;
}
