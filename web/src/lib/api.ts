const BASE = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
const TOKEN_KEY = "vestiarium.token";

import { localeOf, readLang, tr } from "./i18n";
export class ApiError extends Error {
  constructor(
    public status: number,
    public code: string,
    message: string,
    public field: string | null = null,
  ) {
    super(message);
  }
}

// ---------- token (localStorage + subscription for useSyncExternalStore) ----------
const tokenListeners = new Set<() => void>();

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string | null) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
  tokenListeners.forEach((l) => l());
}

export function subscribeToken(l: () => void) {
  tokenListeners.add(l);
  window.addEventListener("storage", l);
  return () => {
    tokenListeners.delete(l);
    window.removeEventListener("storage", l);
  };
}

// ---------- slow server notice (RNF-08: the free plan hibernates) ----------
const SLOW_LIMIT_MS = 4000;
const slowListeners = new Set<() => void>();
let pending = 0;
let slow = false;
let timer: ReturnType<typeof setTimeout> | null = null;

function notifySlow(value: boolean) {
  if (slow === value) return;
  slow = value;
  slowListeners.forEach((l) => l());
}

export function getSlowServer() {
  return slow;
}

export function subscribeSlowServer(l: () => void) {
  slowListeners.add(l);
  return () => {
    slowListeners.delete(l);
  };
}

function startRequest() {
  pending++;
  if (pending === 1) {
    timer = setTimeout(() => notifySlow(true), SLOW_LIMIT_MS);
  }
}

function finishRequest() {
  pending = Math.max(0, pending - 1);
  if (pending === 0) {
    if (timer) clearTimeout(timer);
    timer = null;
    notifySlow(false);
  }
}

// ---------- request ----------
type Params = Record<string, string | number | boolean | null | undefined | (string | number)[]>;

function buildQuery(params?: Params) {
  const q = new URLSearchParams();
  if (!params) return "";
  for (const [k, v] of Object.entries(params)) {
    if (v === null || v === undefined || v === "") continue;
    if (Array.isArray(v)) v.forEach((x) => q.append(k, String(x)));
    else q.append(k, String(v));
  }
  const s = q.toString();
  return s ? `?${s}` : "";
}

export async function api<T>(
  path: string,
  options: { method?: string; body?: unknown; params?: Params; withoutToken?: boolean } = {},
): Promise<T> {
  const headers: Record<string, string> = { "Accept-Language": localeOf(readLang()) };
  const isForm = options.body instanceof FormData; // the browser sets the Content-Type with the boundary
  if (options.body !== undefined && !isForm) headers["Content-Type"] = "application/json";
  const token = options.withoutToken ? null : getToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  startRequest();
  let res: Response;
  try {
    res = await fetch(`${BASE}${path}${buildQuery(options.params)}`, {
      method: options.method ?? "GET",
      headers,
      body: options.body === undefined ? undefined : isForm ? (options.body as FormData) : JSON.stringify(options.body),
    });
  } catch {
    throw new ApiError(0, "NETWORK", tr("Não consegui falar com o servidor. Confira a conexão."));
  } finally {
    finishRequest();
  }

  if (res.status === 401 && !options.withoutToken) {
    setToken(null); // expired token: back to login
  }
  if (!res.ok) {
    let body: { code?: string; message?: string; field?: string | null } = {};
    try {
      body = await res.json();
    } catch {
      /* empty body */
    }
    throw new ApiError(
      res.status,
      body.code ?? "ERROR",
      body.message ?? (res.status === 401 ? tr("Sessão expirada") : tr("Algo deu errado")),
      body.field ?? null,
    );
  }
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}
