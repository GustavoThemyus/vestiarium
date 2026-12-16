"use client";

import Link from "next/link";
import { useState, type ButtonHTMLAttributes, type ReactNode, useLayoutEffect, useRef } from "react";
import { MarcaV } from "./marca";
import { fecharFolha, sairDaTela } from "@/lib/transicoes";
import { IconeFechar, IconeVoltar } from "./icones";

type Variante = "primario" | "secundario" | "perigo" | "fantasma";
type Tamanho = "normal" | "pequeno";

const VARIANTES: Record<Variante, string> = {
  primario: "bg-vinho text-sobre-vinho active:bg-vinho-escuro disabled:opacity-50",
  secundario: "border border-borda bg-cartao text-tinta active:bg-linha/40 disabled:opacity-50",
  perigo: "border border-red-300 dark:border-red-800 bg-cartao text-red-700 dark:text-red-300 active:bg-red-50 dark:active:bg-red-950/50 disabled:opacity-50",
  fantasma: "text-vinho active:bg-linha/50 disabled:opacity-50",
};

const TAMANHOS: Record<Tamanho, string> = {
  normal: "h-14 px-5 text-[15px]",
  pequeno: "h-11 px-5 text-sm",
};

export function Botao({
  variante = "primario",
  tamanho = "normal",
  className = "",
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variante?: Variante; tamanho?: Tamanho }) {
  return (
    <button
      type="button"
      {...props}
      className={`flex min-w-12 items-center justify-center gap-2 whitespace-nowrap rounded-full font-medium transition-colors ${TAMANHOS[tamanho]} ${VARIANTES[variante]} ${className}`}
    />
  );
}

/** Pilula de filtro/escolha. Ativa = preenchida; inativa = branca com fio. */
export function Chip({
  ativo = false,
  onClick,
  onRemover,
  children,
}: {
  ativo?: boolean;
  onClick?: () => void;
  onRemover?: () => void;
  children: ReactNode;
}) {
  const base = ativo ? "border-vinho bg-vinho text-sobre-vinho" : "border-borda bg-cartao text-tinta";
  return (
    <span className={`inline-flex shrink-0 items-center rounded-full border transition-colors ${base}`}>
      <button type="button" onClick={onClick} className={`h-10 text-sm ${onRemover ? "pl-4 pr-2" : "px-4"}`}>
        {children}
      </button>
      {onRemover && (
        <button type="button" onClick={onRemover} aria-label="Remover filtro" className="flex h-10 w-9 items-center justify-center pr-1">
          <IconeFechar width={16} height={16} />
        </button>
      )}
    </span>
  );
}

/** Bolinha de opção escolhida (lista de opções de escolha única): anel vazio, ou anel com miolo cheio quando marcada. */
export function IndicadorRadio({ ativo, className = "" }: { ativo: boolean; className?: string }) {
  return (
    <span
      aria-hidden
      className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full border-2 transition-colors ${
        ativo ? "border-vinho" : "border-borda"
      } ${className}`}
    >
      {ativo && <span className="h-3 w-3 rounded-full bg-vinho" />}
    </span>
  );
}

/** Classes de uma opção de escolha única: marcada = borda forte de vinho e fundo do cartão; as outras, preenchidas e sem borda. */
export function classeOpcao(ativa: boolean) {
  return ativa
    ? "border-vinho bg-cartao ring-1 ring-vinho text-tinta"
    : "border-transparent bg-linha/60 text-tinta/70";
}

/** Interruptor acessivel (ativar/desativar valores de catalogo). */
export function Interruptor({
  ligado,
  onChange,
  rotulo,
  disabled,
}: {
  ligado: boolean;
  onChange: (v: boolean) => void;
  rotulo: string;
  disabled?: boolean;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={ligado}
      aria-label={rotulo}
      disabled={disabled}
      onClick={() => onChange(!ligado)}
      className="flex h-11 w-14 shrink-0 items-center justify-center disabled:opacity-50"
    >
      <span className={`relative h-7 w-12 rounded-full transition-colors ${ligado ? "bg-vinho" : "bg-linha"}`}>
        <span
          className={`absolute top-0.5 h-6 w-6 rounded-full bg-cartao shadow-sm transition-all ${ligado ? "left-[1.4rem]" : "left-0.5"}`}
        />
      </span>
    </button>
  );
}

export function Campo({ rotulo, erro, children }: { rotulo: string; erro?: string; children: ReactNode }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm text-tinta/70">{rotulo}</span>
      {children}
      {erro && <span className="mt-1 block text-sm text-red-700 dark:text-red-300">{erro}</span>}
    </label>
  );
}

export const CLASSE_INPUT =
  "h-14 w-full rounded-2xl border border-borda bg-cartao px-4 text-base outline-none placeholder:text-tinta/40 focus:border-vinho focus:ring-1 focus:ring-vinho";

/** Superficie padrao: cartao branco grande com a borda dos cards (.vidro). */
export const CLASSE_CARTAO = "vidro rounded-3xl bg-cartao";

/** Bloco anônimo com a faixa de luz correndo (ver .esqueleto no globals.css). */
function Osso({ className = "" }: { className?: string }) {
  return <span aria-hidden className={`esqueleto block ${className}`} />;
}

type FormaDoEsqueleto = "cartoes" | "grade" | "linhas" | "chips" | "carrossel" | "tela";

/** Carregamento em esqueleto: a silhueta do que vai aparecer, no lugar de um indicador girando. */
export function Carregando({
  texto = "Carregando…",
  tipo = "cartoes",
  className = "",
}: {
  texto?: string;
  tipo?: FormaDoEsqueleto;
  className?: string;
}) {
  const cartoes = [0, 1, 2].map((i) => (
    <div key={i} className={`${CLASSE_CARTAO} flex flex-col gap-3 p-5`}>
      <Osso className="h-4 w-1/2 rounded-full" />
      <Osso className="h-3 w-4/5 rounded-full" />
    </div>
  ));
  return (
    <div role="status" className={className}>
      <span className="sr-only">{texto}</span>
      {tipo === "cartoes" && <div className="flex flex-col gap-3">{cartoes}</div>}
      {tipo === "grade" && (
        <div className="grid grid-cols-2 gap-3">
          {[0, 1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="flex flex-col gap-2">
              <Osso className="aspect-square w-full rounded-3xl" />
              <Osso className="h-3 w-2/3 rounded-full" />
            </div>
          ))}
        </div>
      )}
      {tipo === "linhas" && (
        <div className="flex flex-col gap-2">
          <Osso className="h-4 w-3/4 rounded-full" />
          <Osso className="h-4 w-1/2 rounded-full" />
        </div>
      )}
      {tipo === "chips" && (
        <div className="flex gap-2">
          {["w-24", "w-20", "w-28"].map((w) => (
            <Osso key={w} className={`h-11 ${w} rounded-full`} />
          ))}
        </div>
      )}
      {tipo === "carrossel" && (
        <div className="flex gap-3 overflow-hidden px-5 py-2">
          {[0, 1, 2].map((i) => (
            <Osso key={i} className="h-28 w-28 shrink-0 rounded-2xl" />
          ))}
        </div>
      )}
      {tipo === "tela" && (
        <div className="flex flex-col gap-4 px-5 pt-[calc(1rem+env(safe-area-inset-top))]">
          <Osso className="mx-auto h-6 w-40 rounded-full" />
          <Osso className="aspect-[4/5] w-full rounded-3xl" />
          {cartoes[0]}
        </div>
      )}
    </div>
  );
}

export function Erro({ mensagem }: { mensagem: string }) {
  return (
    <p role="alert" className="rounded-2xl bg-red-50 dark:bg-red-950/50 px-4 py-3 text-sm text-red-800 dark:text-red-200">
      {mensagem}
    </p>
  );
}

export function Vazio({ titulo, texto, children }: { titulo: string; texto?: string; children?: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-3 px-8 py-16 text-center">
      <p className="titulo-serif text-2xl">{titulo}</p>
      {texto && <p className="max-w-xs text-sm leading-relaxed text-tinta/60">{texto}</p>}
      {children}
    </div>
  );
}

/** Pergunta antes de apagar de vez. Mostra a mensagem do servidor se ele recusar (ex.: valor em uso). */
export function ConfirmarExclusao({
  alvo,
  texto,
  rotuloConfirmar = "Apagar",
  titulo = "Apagar?",
  onConfirmar,
  onFechar,
}: {
  alvo: string | null;
  texto: string;
  rotuloConfirmar?: string;
  titulo?: string;
  onConfirmar: () => Promise<void>;
  onFechar: () => void;
}) {
  const [erro, setErro] = useState<string | null>(null);
  const [apagando, setApagando] = useState(false);

  function fechar() {
    setErro(null);
    onFechar();
  }

  async function confirmar() {
    setErro(null);
    setApagando(true);
    try {
      await onConfirmar();
      fechar();
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setApagando(false);
    }
  }

  return (
    <Sheet aberto={alvo !== null} onFechar={fechar} titulo={titulo}>
      <div className="flex flex-col gap-4">
        <p className="text-base leading-relaxed">
          <strong className="font-medium">{alvo}</strong>
          <span className="text-tinta/70"> {texto}</span>
        </p>
        {erro && <Erro mensagem={erro} />}
        <div className="flex gap-3">
          <Botao variante="secundario" className="flex-1" onClick={fechar} disabled={apagando}>
            Cancelar
          </Botao>
          <Botao variante="perigo" className="flex-1" onClick={confirmar} disabled={apagando}>
            {apagando ? "Aguarde…" : rotuloConfirmar}
          </Botao>
        </div>
      </div>
    </Sheet>
  );
}

export function Sheet({
  aberto,
  onFechar,
  titulo,
  children,
}: {
  aberto: boolean;
  onFechar: () => void;
  titulo: string;
  children: ReactNode;
}) {
  const fundo = useRef<HTMLDivElement>(null);
  const rolagem = useRef(0);

  // ao fechar (ou a tela tirar a folha), ela desce de volta em vez de sumir
  useLayoutEffect(() => {
    const el = fundo.current;
    if (!aberto || !el) return;
    return () => {
      // a microtarefa roda antes da pintura; se o elemento continua no documento, não foi um fechamento
      queueMicrotask(() => {
        if (!el.isConnected) fecharFolha(el, rolagem.current);
      });
    };
  }, [aberto]);

  if (!aberto) return null;
  return (
    <div ref={fundo} data-folha className="folha-fundo fixed inset-0 z-40 flex items-end bg-tinta/40" onClick={onFechar}>
      <div
        role="dialog"
        aria-label={titulo}
        onScroll={(e) => (rolagem.current = e.currentTarget.scrollTop)}
        className="folha-painel mx-auto max-h-[88dvh] w-full max-w-xl overflow-y-auto rounded-t-[2rem] bg-creme px-5 pb-[calc(1.25rem+env(safe-area-inset-bottom))] pt-3"
        onClick={(e) => e.stopPropagation()}
      >
        <div aria-hidden className="mx-auto mb-3 h-1 w-10 rounded-full bg-linha" />
        <div className="mb-4 flex items-center justify-between">
          <h2 className="titulo-serif text-2xl">{titulo}</h2>
          <button
            type="button"
            onClick={onFechar}
            aria-label="Fechar"
            className="flex h-10 w-10 items-center justify-center rounded-full bg-cartao"
          >
            <IconeFechar width={20} height={20} />
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

/**
 * Cabecalho de tela. Sem `voltar` (telas raiz das abas): o V onde ficava o titulo (a esquerda), o titulo serifado no
 * meio e a acao a direita. Se a acao for larga, o titulo pode sair do centro.
 * Com `voltar`: botao circular, titulo pequeno centralizado (telas internas).
 */
export function CabecalhoTela({ titulo, acao, voltar }: { titulo: string; acao?: ReactNode; voltar?: string }) {
  const topo = "pt-[calc(0.75rem+env(safe-area-inset-top))]";
  if (voltar) {
    return (
      <header className={`sticky top-0 z-10 bg-creme px-4 pb-3 ${topo}`}>
        <div className="grid grid-cols-[3rem_1fr_3rem] items-center gap-2">
          <Link href={voltar} onClick={sairDaTela} aria-label="Voltar" className="flex h-11 w-11 items-center justify-center rounded-full bg-cartao">
            <IconeVoltar width={22} height={22} />
          </Link>
          <h1 className="truncate text-center text-base font-medium">{titulo}</h1>
          <div className="flex justify-end">{acao}</div>
        </div>
      </header>
    );
  }
  return (
    <header className={`sticky top-0 z-10 bg-creme px-5 pb-3 ${topo}`}>
      <div className="grid min-h-11 grid-cols-[1fr_auto_1fr] items-center gap-3">
        <div className="flex justify-start">
          <MarcaV className="h-6 w-auto text-vinho" />
        </div>
        <h1 className="titulo-serif truncate text-center text-[1.5rem] leading-tight">{titulo}</h1>
        <div className="flex justify-end">{acao}</div>
      </div>
    </header>
  );
}

export function mensagemDeErro(e: unknown): string {
  return e instanceof Error ? e.message : "Algo deu errado";
}
