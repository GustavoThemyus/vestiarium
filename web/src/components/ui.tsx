"use client";

import { Trash2, X } from "lucide-react";
import Link from "next/link";
import { useState, type ButtonHTMLAttributes, type ReactNode, useLayoutEffect, useRef, useSyncExternalStore } from "react";
import { LogoV } from "./logo";
import { closeSheet, leaveScreen } from "@/lib/transitions";
import { CloseIcon, BackIcon } from "./icons";
import { tr, useT } from "@/lib/i18n";

type Variant = "primary" | "secondary" | "danger" | "ghost";
type Size = "normal" | "small";

const VARIANTS: Record<Variant, string> = {
  primary: "bg-wine text-on-wine active:bg-wine-dark disabled:opacity-50",
  secondary: "border border-edge bg-card text-ink active:bg-line/40 disabled:opacity-50",
  danger: "border border-red-300 dark:border-red-800 bg-card text-red-700 dark:text-red-300 active:bg-red-50 dark:active:bg-red-950/50 disabled:opacity-50",
  ghost: "text-wine active:bg-line/50 disabled:opacity-50",
};

const SIZES: Record<Size, string> = {
  normal: "h-14 px-5 text-[15px] [&>svg]:size-5 [&>svg]:shrink-0",
  small: "h-11 px-5 text-sm [&>svg]:size-[18px] [&>svg]:shrink-0",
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

/** Filter/choice pill. Active = filled; inactive = white with a hairline. */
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
  const t = useT();
  const base = active ? "border-wine bg-wine text-on-wine" : "border-edge bg-card text-ink";
  return (
    <span className={`inline-flex shrink-0 items-center rounded-full border transition-colors ${base}`}>
      <button type="button" onClick={onClick} className={`h-10 text-sm ${onRemove ? "pl-4 pr-2" : "px-4"}`}>
        {children}
      </button>
      {onRemove && (
        <button type="button" onClick={onRemove} aria-label={t("Remover filtro")} className="flex h-10 w-9 items-center justify-center pr-1">
          <CloseIcon width={16} height={16} />
        </button>
      )}
    </span>
  );
}

/** Dot of the chosen option (single-choice lists): empty ring, or ring with a filled center when selected. */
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

/**
 * Classes of a single-choice option: selected = strong wine border and card background; the others are filled
 * and borderless.
 */
export function optionClass(isCurrent: boolean) {
  return isCurrent
    ? "border-wine bg-card ring-1 ring-wine text-ink"
    : "border-transparent bg-line/60 text-ink/70";
}

/** Accessible switch (enable/disable catalog values). */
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

/** Default surface: large white card with the card border (.glass). */
export const CARD_CLASS = "glass rounded-3xl bg-card";

/** Anonymous block with a running band of light (see .skeleton in globals.css). */
function Bone({ className = "" }: { className?: string }) {
  return <span aria-hidden className={`skeleton block ${className}`} />;
}

type SkeletonShape = "cards" | "grid" | "rows" | "chips" | "carousel" | "screen";

/** Skeleton loading: the silhouette of what is about to appear, instead of a spinner. */
export function Loading({
  text,
  type = "cards",
  className = "",
}: {
  text?: string;
  type?: SkeletonShape;
  className?: string;
}) {
  const t = useT();
  const cards = [0, 1, 2].map((i) => (
    <div key={i} className={`${CARD_CLASS} flex flex-col gap-3 p-5`}>
      <Bone className="h-4 w-1/2 rounded-full" />
      <Bone className="h-3 w-4/5 rounded-full" />
    </div>
  ));
  return (
    <div role="status" className={className}>
      <span className="sr-only">{text ?? t("Carregando…")}</span>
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

/** Asks before deleting for good. Shows the server's message if it refuses (e.g. value in use). */
export function ConfirmDelete({
  target,
  text,
  confirmLabel,
  title,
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
  const t = useT();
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
    <Sheet open={target !== null} onClose={close} title={title ?? t("Apagar?")}>
      <div className="flex flex-col gap-4">
        <p className="text-base leading-relaxed">
          <strong className="font-medium">{target}</strong>
          <span className="text-ink/70"> {text}</span>
        </p>
        {error && <ErrorBanner message={error} />}
        <div className="flex gap-3">
          <Button variant="secondary" className="flex-1" onClick={close} disabled={deleting}>
            <X />
            {t("Cancelar")}
          </Button>
          <Button variant="danger" className="flex-1" onClick={confirm} disabled={deleting}>
            <Trash2 />
            {deleting ? t("Aguarde…") : confirmLabel ?? t("Apagar")}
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
  const t = useT();
  const backdrop = useRef<HTMLDivElement>(null);
  const scrollPosition = useRef(0);

  // on close (or when the screen removes the sheet), it slides back down instead of vanishing
  useLayoutEffect(() => {
    const el = backdrop.current;
    if (!open || !el) return;
    return () => {
      // the microtask runs before paint; if the element is still in the document, it was not a close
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
            aria-label={t("Fechar")}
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
 * Screen header. Without `voltar` (tab root screens): the V where the title used to be (left), the serif title
 * in the middle and the action on the right. A wide action can push the title off center. With `voltar`: round
 * button, small centered title (internal screens).
 */
function subscribeScroll(notice: () => void) {
  window.addEventListener("scroll", notice, { passive: true });
  return () => window.removeEventListener("scroll", notice);
}

export function ScreenHeader({ title, action, backHref }: { title: string; action?: ReactNode; backHref?: string }) {
  const t = useT();
  const scrolled = useSyncExternalStore(subscribeScroll, () => window.scrollY > 2, () => false);
  const top = "pt-[calc(0.75rem+env(safe-area-inset-top))]";
  if (backHref) {
    return (
      <header data-scrolled={scrolled || undefined} className={`fade-below sticky top-0 z-10 bg-cream px-4 pb-3 ${top}`}>
        <div className="grid grid-cols-[3rem_1fr_3rem] items-center gap-2">
          <Link href={backHref} onClick={leaveScreen} aria-label={t("Voltar")} className="flex h-11 w-11 items-center justify-center rounded-full bg-card">
            <BackIcon width={22} height={22} />
          </Link>
          <h1 className="truncate text-center text-base font-medium">{title}</h1>
          <div className="flex justify-end">{action}</div>
        </div>
      </header>
    );
  }
  return (
    <header data-scrolled={scrolled || undefined} className={`fade-below sticky top-0 z-10 bg-cream px-5 pb-3 ${top}`}>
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
  return e instanceof Error ? e.message : tr("Algo deu errado");
}
