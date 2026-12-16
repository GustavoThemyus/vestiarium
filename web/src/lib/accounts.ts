"use client";

import { useMemo, useSyncExternalStore } from "react";

/**
 * Accounts that signed in on this device. They live only in this browser's localStorage (as the token already
 * did): the list feeds the account picker and keeps each one's token to get in with one tap.
 */
export interface SavedAccount {
  id: number;
  name: string;
  email: string;
  photoUrl: string | null;
  /** null = the person signed out: the password is needed again. */
  token: string | null;
}

const ACCOUNTS_KEY = "vestiarium.contas";
const ACTIVITY_KEY = "vestiarium.atividade";
/** After this long without use, coming back to the app shows the account picker. */
export const AWAY_MS = 20 * 60 * 1000;

/** Accounts saved before the English rename use `nome` and `fotoUrl`; they are still read. */
type StoredAccount = SavedAccount & { nome?: string; fotoUrl?: string | null };

function parseAccounts(raw: string): SavedAccount[] {
  try {
    const list = JSON.parse(raw);
    if (!Array.isArray(list)) return [];
    return (list as StoredAccount[]).map(({ nome, fotoUrl, ...account }) => ({
      ...account,
      name: account.name ?? nome ?? "",
      photoUrl: account.photoUrl ?? fotoUrl ?? null,
    }));
  } catch {
    return [];
  }
}

export function readAccounts(): SavedAccount[] {
  try {
    return parseAccounts(localStorage.getItem(ACCOUNTS_KEY) ?? "[]");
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

/** The device's account list, always current. null = not hydrated in the browser yet. */
export function useSavedAccounts(): SavedAccount[] | null {
  const raw = useSyncExternalStore(
    subscribe,
    () => localStorage.getItem(ACCOUNTS_KEY) ?? "[]",
    () => null,
  );
  return useMemo(() => (raw === null ? null : parseAccounts(raw)), [raw]);
}

export function registerAccount(values: Omit<SavedAccount, "token">, token: string) {
  const rest = readAccounts().filter((c) => c.id !== values.id);
  // the active account goes to the top; the others keep their order
  save([{ ...values, token }, ...rest]);
}

/** Sign out: the account stays in the list, but without the token. */
export function signOut(id: number) {
  save(readAccounts().map((c) => (c.id === id ? { ...c, token: null } : c)));
}

export function forgetAccount(id: number) {
  save(readAccounts().filter((c) => c.id !== id));
}

export function hasAccounts(): boolean {
  return readAccounts().length > 0;
}

/** The token is a JWT: the expiry (`exp`, in seconds) is in the middle. Valid if more than 1 minute remains. */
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

/** How long (ms) the app has been unused; null if never measured. */
export function idleDuration(): number | null {
  const v = Number(localStorage.getItem(ACTIVITY_KEY));
  return v > 0 ? Date.now() - v : null;
}

/** Only accepts internal paths, so the URL's `back` cannot become a redirect to another site. */
export function safePath(value: string | null, standard = "/pieces"): string {
  return value && value.startsWith("/") && !value.startsWith("//") ? value : standard;
}
