"use client";

import Link from "next/link";
import { useState, type ButtonHTMLAttributes, type ReactNode, useLayoutEffect, useRef } from "react";
import { LogoV } from "./logo";
import { closeSheet, leaveScreen } from "@/lib/transitions";
import { CloseIcon, BackIcon } from "./icons";

type Variant = "primary" | "secondary" | "danger" | "ghost";
type Size = "normal" | "small";

const VARIANTS: Record<Variant, string> = {
  primary: "bg-wine text-on-wine active:bg-wine-dark disabled:opacity-50",
  secondary: "border border-edge bg-card text-ink active:bg-line/40 disabled:opacity-50",
  danger: "border border-red-300 dark:border-red-800 bg-card text-red-700 dark:text-red-300 active:bg-red-50 dark:active:bg-red-950/50 disabled:opacity-50",
  ghost: "text-wine active:bg-line/50 disabled:opacity-50",
};

const SIZES: Record<Size, string> = {
  normal: "h-14 px-5 text-[15px]",
  small: "h-11 px-5 text-sm",
};

export function Button({
  variant = "primary",
  size = "normal",
  className = "",
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant; size?: Size }) {
  return (
    <button
      type="button"
      {...props}
      className={`flex min-w-12 items-center justify-center gap-2 whitespace-nowrap rounded-full font-medium transition-colors ${SIZES[size]} ${VARIANTS[variant]} ${className}`}
    />
  );
}

/** Pilula de filtro/escolha. Ativa = preenchida; inativa = branca com fio. */
export function Chip({
  active = false,
  onClick,
  onRemove,
  children,
}: {
  active?: boolean;
  onClick?: () => void;
  onRemove?: () => void;
  children: ReactNode;
}) {
  const base = active ? "border-wine bg-wine text-on-wine" : "border-edge bg-card text-ink";
  return (
    <span className={`inline-flex shrink-0 items-center rounded-full border transition-colors ${base}`}>
      <button type="button" onClick={onClick} className={`h-10 text-sm ${onRemove ? "pl-4 pr-2" : "px-4"}`}>
        {children}
      </button>
      {onRemove && (
        <button type="button" onClick={onRemove} aria-label="Remover filtro" className="flex h-10 w-9 items-center justify-center pr-1">
          <CloseIcon width={16} height={16} />
        </button>
      )}
    </span>
  );
}

/** Bolinha de opção escolhida (lista de opções de escolha única): anel vazio, ou anel com miolo cheio quando marcada. */
export function RadioMark({ active, className = "" }: { active: boolean; className?: string }) {
  return (
    <span
      aria-hidden
      className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full border-2 transition-colors ${
        active ? "border-wine" : "border-edge"
      } ${className}`}
    >
      {active && <span className="h-3 w-3 rounded-full bg-wine" />}
    </span>
  );
}

/** Classes de uma opção de escolha única: marcada = borda forte de vinho e fundo do cartão; as outras, preenchidas e sem borda. */
export function optionClass(isCurrent: boolean) {
  return isCurrent
    ? "border-wine bg-card ring-1 ring-wine text-ink"
    : "border-transparent bg-line/60 text-ink/70";
}

/** Interruptor acessivel (ativar/desativar valores de catalogo). */
export function Toggle({
  enabledOn,
  onChange,
  label,
  disabled,
}: {
  enabledOn: boolean;
  onChange: (v: boolean) => void;
  label: string;
  disabled?: boolean;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={enabledOn}
      aria-label={label}
      disabled={disabled}
      onClick={() => onChange(!enabledOn)}
      className="flex h-11 w-14 shrink-0 items-center justify-center disabled:opacity-50"
    >
      <span className={`relative h-7 w-12 rounded-full transition-colors ${enabledOn ? "bg-wine" : "bg-line"}`}>
        <span
          className={`absolute top-0.5 h-6 w-6 rounded-full bg-card shadow-sm transition-all ${enabledOn ? "left-[1.4rem]" : "left-0.5"}`}
        />
      </span>
    </button>
  );
}

export function Field({ label, error, children }: { label: string; error?: string; children: ReactNode }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm text-ink/70">{label}</span>
      {children}
      {error && <span className="mt-1 block text-sm text-red-700 dark:text-red-300">{error}</span>}
    </label>
  );
}

export const INPUT_CLASS =
  "h-14 w-full rounded-2xl border border-edge bg-card px-4 text-base outline-none placeholder:text-ink/40 focus:border-wine focus:ring-1 focus:ring-wine";

/** Superficie padrao: cartao branco grande com a borda dos cards (.glass). */
export const CARD_CLASS = "glass rounded-3xl bg-card";

/** Bloco anônimo com a faixa de luz correndo (ver .skeleton no globals.css). */
function Bone({ className = "" }: { className?: string }) {
  return <span aria-hidden className={`skeleton block ${className}`} />;
}

type SkeletonShape = "cards" | "grid" | "rows" | "chips" | "carousel" | "screen";

/** Carregamento em skeleton: a silhueta do que vai aparecer, no lugar de um indicador girando. */
export function Loading({
  text = "Carregando…",
  type = "cards",
  className = "",
}: {
  text?: string;
  type?: SkeletonShape;
  className?: string;
}) {
  const cards = [0, 1, 2].map((i) => (
    <div key={i} className={`${CARD_CLASS} flex flex-col gap-3 p-5`}>
      <Bone className="h-4 w-1/2 rounded-full" />
      <Bone className="h-3 w-4/5 rounded-full" />
    </div>
  ));
  return (
    <div role="status" className={className}>
      <span className="sr-only">{text}</span>
      {type === "cards" && <div className="flex flex-col gap-3">{cards}</div>}
      {type === "grid" && (
        <div className="grid grid-cols-2 gap-3">
          {[0, 1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="flex flex-col gap-2">
              <Bone className="aspect-square w-full rounded-3xl" />
              <Bone className="h-3 w-2/3 rounded-full" />
            </div>
          ))}
        </div>
      )}
      {type === "rows" && (
        <div className="flex flex-col gap-2">
          <Bone className="h-4 w-3/4 rounded-full" />
          <Bone className="h-4 w-1/2 rounded-full" />
        </div>
      )}
      {type === "chips" && (
        <div className="flex gap-2">
          {["w-24", "w-20", "w-28"].map((w) => (
            <Bone key={w} className={`h-11 ${w} rounded-full`} />
          ))}
        </div>
      )}
      {type === "carousel" && (
        <div className="flex gap-3 overflow-hidden px-5 py-2">
          {[0, 1, 2].map((i) => (
            <Bone key={i} className="h-28 w-28 shrink-0 rounded-2xl" />
          ))}
        </div>
      )}
      {type === "screen" && (
        <div className="flex flex-col gap-4 px-5 pt-[calc(1rem+env(safe-area-inset-top))]">
          <Bone className="mx-auto h-6 w-40 rounded-full" />
          <Bone className="aspect-[4/5] w-full rounded-3xl" />
          {cards[0]}
        </div>
      )}
    </div>
  );
}

export function ErrorBanner({ message }: { message: string }) {
  return (
    <p role="alert" className="rounded-2xl bg-red-50 dark:bg-red-950/50 px-4 py-3 text-sm text-red-800 dark:text-red-200">
      {message}
    </p>
  );
}

export function EmptyState({ title, text, children }: { title: string; text?: string; children?: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-3 px-8 py-16 text-center">
      <p className="title-serif text-2xl">{title}</p>
      {text && <p className="max-w-xs text-sm leading-relaxed text-ink/60">{text}</p>}
      {children}
    </div>
  );
}

/** Pergunta antes de apagar de vez. Mostra a mensagem do servidor se ele recusar (ex.: valor em uso). */
export function ConfirmDelete({
  target,
  text,
  confirmLabel = "Apagar",
  title = "Apagar?",
  onConfirm,
  onClose,
}: {
  target: string | null;
  text: string;
  confirmLabel?: string;
  title?: string;
  onConfirm: () => Promise<void>;
  onClose: () => void;
}) {
  const [error, setError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState(false);

  function close() {
    setError(null);
    onClose();
  }

  async function confirm() {
    setError(null);
    setDeleting(true);
    try {
      await onConfirm();
      close();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setDeleting(false);
    }
  }

  return (
    <Sheet open={target !== null} onClose={close} title={title}>
      <div className="flex flex-col gap-4">
        <p className="text-base leading-relaxed">
          <strong className="font-medium">{target}</strong>
          <span className="text-ink/70"> {text}</span>
        </p>
        {error && <ErrorBanner message={error} />}
        <div className="flex gap-3">
          <Button variant="secondary" className="flex-1" onClick={close} disabled={deleting}>
            Cancelar
          </Button>
          <Button variant="danger" className="flex-1" onClick={confirm} disabled={deleting}>
            {deleting ? "Aguarde…" : confirmLabel}
          </Button>
        </div>
      </div>
    </Sheet>
  );
}

export function Sheet({
  open,
  onClose,
  title,
  children,
}: {
  open: boolean;
  onClose: () => void;
  title: string;
  children: ReactNode;
}) {
  const backdrop = useRef<HTMLDivElement>(null);
  const scrollPosition = useRef(0);

  // ao fechar (ou a tela tirar a folha), ela desce de volta em vez de sumir
  useLayoutEffect(() => {
    const el = backdrop.current;
    if (!open || !el) return;
    return () => {
      // a microtarefa roda antes da pintura; se o elemento continua no documento, não foi um fechamento
      queueMicrotask(() => {
        if (!el.isConnected) closeSheet(el, scrollPosition.current);
      });
    };
  }, [open]);

  if (!open) return null;
  return (
    <div ref={backdrop} data-overlay className="sheet-backdrop fixed inset-0 z-40 flex items-end bg-ink/40" onClick={onClose}>
      <div
        role="dialog"
        aria-label={title}
        onScroll={(e) => (scrollPosition.current = e.currentTarget.scrollTop)}
        className="sheet-panel mx-auto max-h-[88dvh] w-full max-w-xl overflow-y-auto rounded-t-[2rem] bg-cream px-5 pb-[calc(1.25rem+env(safe-area-inset-bottom))] pt-3"
        onClick={(e) => e.stopPropagation()}
      >
        <div aria-hidden className="mx-auto mb-3 h-1 w-10 rounded-full bg-line" />
        <div className="mb-4 flex items-center justify-between">
          <h2 className="title-serif text-2xl">{title}</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Fechar"
            className="flex h-10 w-10 items-center justify-center rounded-full bg-card"
          >
            <CloseIcon width={20} height={20} />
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
export function ScreenHeader({ title, action, backHref }: { title: string; action?: ReactNode; backHref?: string }) {
  const top = "pt-[calc(0.75rem+env(safe-area-inset-top))]";
  if (backHref) {
    return (
      <header className={`sticky top-0 z-10 bg-cream px-4 pb-3 ${top}`}>
        <div className="grid grid-cols-[3rem_1fr_3rem] items-center gap-2">
          <Link href={backHref} onClick={leaveScreen} aria-label="Voltar" className="flex h-11 w-11 items-center justify-center rounded-full bg-card">
            <BackIcon width={22} height={22} />
          </Link>
          <h1 className="truncate text-center text-base font-medium">{title}</h1>
          <div className="flex justify-end">{action}</div>
        </div>
      </header>
    );
  }
  return (
    <header className={`sticky top-0 z-10 bg-cream px-5 pb-3 ${top}`}>
      <div className="grid min-h-11 grid-cols-[1fr_auto_1fr] items-center gap-3">
        <div className="flex justify-start">
          <LogoV className="h-6 w-auto text-wine" />
        </div>
        <h1 className="title-serif truncate text-center text-[1.5rem] leading-tight">{title}</h1>
        <div className="flex justify-end">{action}</div>
      </div>
    </header>
  );
}

export function errorMessage(e: unknown): string {
  return e instanceof Error ? e.message : "Algo deu errado";
}
