"use client";

import { useMemo, useSyncExternalStore } from "react";

/**
 * Contas que entraram neste aparelho. Ficam só no localStorage deste navegador (como o token já ficava):
 * a lista alimenta a tela "Escolha uma conta" e guarda o token de cada uma para entrar com um toque.
 */
export interface ContaSalva {
  id: number;
  nome: string;
  email: string;
  fotoUrl: string | null;
  /** null = a pessoa saiu da conta: precisa digitar a senha de novo. */
  token: string | null;
}

const CHAVE_CONTAS = "vestiarium.contas";
const CHAVE_ATIVIDADE = "vestiarium.atividade";
/** Depois de tanto tempo sem usar, ao voltar para o app aparece a escolha de conta. */
export const AUSENCIA_MS = 20 * 60 * 1000;

export function lerContas(): ContaSalva[] {
  try {
    const lista = JSON.parse(localStorage.getItem(CHAVE_CONTAS) ?? "[]");
    return Array.isArray(lista) ? lista : [];
  } catch {
    return [];
  }
}

const EVENTO = "vestiarium:contas";

function gravar(contas: ContaSalva[]) {
  localStorage.setItem(CHAVE_CONTAS, JSON.stringify(contas));
  window.dispatchEvent(new Event(EVENTO));
}

function assinar(aviso: () => void) {
  window.addEventListener(EVENTO, aviso);
  window.addEventListener("storage", aviso);
  return () => {
    window.removeEventListener(EVENTO, aviso);
    window.removeEventListener("storage", aviso);
  };
}

/** A lista de contas do aparelho, sempre atual. null = ainda nao hidratou no navegador. */
export function useContasSalvas(): ContaSalva[] | null {
  const bruto = useSyncExternalStore(
    assinar,
    () => localStorage.getItem(CHAVE_CONTAS) ?? "[]",
    () => null,
  );
  return useMemo(() => {
    if (bruto === null) return null;
    try {
      const lista = JSON.parse(bruto);
      return Array.isArray(lista) ? (lista as ContaSalva[]) : [];
    } catch {
      return [];
    }
  }, [bruto]);
}

export function registrarConta(dados: Omit<ContaSalva, "token">, token: string) {
  const resto = lerContas().filter((c) => c.id !== dados.id);
  // a conta ativa vai para o topo; as outras mantem a ordem
  gravar([{ ...dados, token }, ...resto]);
}

/** Sair da conta: ela continua na lista, mas sem o token. */
export function sairDaConta(id: number) {
  gravar(lerContas().map((c) => (c.id === id ? { ...c, token: null } : c)));
}

export function esquecerConta(id: number) {
  gravar(lerContas().filter((c) => c.id !== id));
}

export function temContas(): boolean {
  return lerContas().length > 0;
}

/** O token e um JWT: o vencimento (`exp`, em segundos) fica no meio. Vale se faltar mais de 1 minuto. */
export function tokenValido(token: string | null): boolean {
  if (!token) return false;
  try {
    const carga = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
    return typeof carga.exp === "number" && carga.exp * 1000 - Date.now() > 60_000;
  } catch {
    return false;
  }
}

export function marcarAtividade() {
  localStorage.setItem(CHAVE_ATIVIDADE, String(Date.now()));
}

/** Há quanto tempo (ms) o app não é usado; null se nunca foi medido. */
export function tempoSemUso(): number | null {
  const v = Number(localStorage.getItem(CHAVE_ATIVIDADE));
  return v > 0 ? Date.now() - v : null;
}

/** Só aceita caminho interno, para o `voltar` da URL não virar redirecionamento para outro site. */
export function caminhoSeguro(valor: string | null, padrao = "/pecas"): string {
  return valor && valor.startsWith("/") && !valor.startsWith("//") ? valor : padrao;
}
