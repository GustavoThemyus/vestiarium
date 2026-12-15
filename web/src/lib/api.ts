const BASE = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
const TOKEN_KEY = "vestiarium.token";

export class ApiError extends Error {
  constructor(
    public status: number,
    public codigo: string,
    mensagem: string,
    public campo: string | null = null,
  ) {
    super(mensagem);
  }
}

// ---------- token (localStorage + assinatura para useSyncExternalStore) ----------
const ouvintesToken = new Set<() => void>();

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string | null) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
  ouvintesToken.forEach((l) => l());
}

export function subscribeToken(l: () => void) {
  ouvintesToken.add(l);
  window.addEventListener("storage", l);
  return () => {
    ouvintesToken.delete(l);
    window.removeEventListener("storage", l);
  };
}

// ---------- aviso de servidor lento (RNF-08: plano gratuito hiberna) ----------
const LIMITE_LENTO_MS = 4000;
const ouvintesLento = new Set<() => void>();
let pendentes = 0;
let lento = false;
let temporizador: ReturnType<typeof setTimeout> | null = null;

function notificarLento(valor: boolean) {
  if (lento === valor) return;
  lento = valor;
  ouvintesLento.forEach((l) => l());
}

export function getServidorLento() {
  return lento;
}

export function subscribeServidorLento(l: () => void) {
  ouvintesLento.add(l);
  return () => {
    ouvintesLento.delete(l);
  };
}

function iniciarRequisicao() {
  pendentes++;
  if (pendentes === 1) {
    temporizador = setTimeout(() => notificarLento(true), LIMITE_LENTO_MS);
  }
}

function terminarRequisicao() {
  pendentes = Math.max(0, pendentes - 1);
  if (pendentes === 0) {
    if (temporizador) clearTimeout(temporizador);
    temporizador = null;
    notificarLento(false);
  }
}

// ---------- requisicao ----------
type Params = Record<string, string | number | boolean | null | undefined | (string | number)[]>;

function montarQuery(params?: Params) {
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
  caminho: string,
  opcoes: { metodo?: string; corpo?: unknown; params?: Params; semToken?: boolean } = {},
): Promise<T> {
  const headers: Record<string, string> = {};
  const ehForm = opcoes.corpo instanceof FormData; // o navegador define o Content-Type com o boundary
  if (opcoes.corpo !== undefined && !ehForm) headers["Content-Type"] = "application/json";
  const token = opcoes.semToken ? null : getToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  iniciarRequisicao();
  let res: Response;
  try {
    res = await fetch(`${BASE}${caminho}${montarQuery(opcoes.params)}`, {
      method: opcoes.metodo ?? "GET",
      headers,
      body: opcoes.corpo === undefined ? undefined : ehForm ? (opcoes.corpo as FormData) : JSON.stringify(opcoes.corpo),
    });
  } catch {
    throw new ApiError(0, "REDE", "Não consegui falar com o servidor. Confira a conexão.");
  } finally {
    terminarRequisicao();
  }

  if (res.status === 401 && !opcoes.semToken) {
    setToken(null); // token vencido: volta para o login
  }
  if (!res.ok) {
    let corpo: { codigo?: string; mensagem?: string; campo?: string | null } = {};
    try {
      corpo = await res.json();
    } catch {
      /* corpo vazio */
    }
    throw new ApiError(
      res.status,
      corpo.codigo ?? "ERRO",
      corpo.mensagem ?? (res.status === 401 ? "Sessão expirada" : "Algo deu errado"),
      corpo.campo ?? null,
    );
  }
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}
