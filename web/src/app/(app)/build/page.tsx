"use client";

import { Bookmark, Check, LoaderCircle, Sparkles } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { Collage, Thumbnail } from "@/components/collage";
import { CheckIcon } from "@/components/icons";
import { Button, ScreenHeader, CARD_CLASS, INPUT_CLASS, Loading, Chip, ErrorBanner, Toggle, Sheet, errorMessage } from "@/components/ui";
import { useLook, useOccasions, useSlotPieces, useSaveLook } from "@/lib/queries";
import type { Look, Piece, PieceSummary, Slot } from "@/lib/types";
import { useT } from "@/lib/i18n";
import { useAssistantActive, useLookNames } from "@/lib/assistant";

interface ChoiceGroup {
  top?: PieceSummary;
  base?: PieceSummary;
  onlyOne?: PieceSummary;
  layer?: PieceSummary;
  footwear?: PieceSummary;
  bag?: PieceSummary;
  accessories: PieceSummary[];
}

type SingleSlot = "top" | "base" | "onlyOne" | "layer" | "footwear" | "bag";

const STORAGE_KEY: Record<Exclude<Slot, "ACESSORIO">, SingleSlot> = {
  TOPO: "top",
  BASE: "base",
  PECA_UNICA: "onlyOne",
  TERCEIRA_PECA: "layer",
  CALCADO: "footwear",
  BOLSA: "bag",
};

const MAX_ACCESSORIES = 3; // RN-03

function summary(p: Piece | PieceSummary): PieceSummary {
  return {
    id: p.id,
    name: p.name,
    slot: p.slot,
    categoryId: p.categoryId,
    primaryColorId: p.primaryColorId,
    photoUrl: p.photoUrl,
    available: p.available,
  };
}

function fromLook(look?: Look): ChoiceGroup {
  const e: ChoiceGroup = { accessories: [] };
  for (const p of look?.items ?? []) {
    if (p.slot === "ACESSORIO") e.accessories.push(p);
    else e[STORAGE_KEY[p.slot]] = p;
  }
  return e;
}

/** Collage order: top/one-piece, bottom, footwear, then third piece, bag and accessories. */
function inOrder(e: ChoiceGroup): PieceSummary[] {
  return [e.top, e.onlyOne, e.base, e.footwear, e.layer, e.bag, ...e.accessories].filter(
    (p): p is PieceSummary => !!p,
  );
}

/** Only guides the screen; the server decides whether the look is valid (RN-01 to RN-04). */
function whatIsMissing(e: ChoiceGroup, onePieceMode: boolean): string | null {
  if (onePieceMode && !e.onlyOne) return "Escolha a peça única";
  if (!onePieceMode && !e.top) return "Escolha a parte de cima";
  if (!onePieceMode && !e.base) return "Escolha a parte de baixo";
  if (!e.footwear) return "Escolha o calçado";
  return null;
}

function Carousel({
  title,
  help,
  slot,
  selected,
  onChoose,
}: {
  title: string;
  help?: string;
  slot: Slot;
  selected: number[];
  onChoose: (p: Piece) => void;
}) {
  const t = useT();
  const pieces = useSlotPieces(slot);
  return (
    <section aria-label={title} className={`${CARD_CLASS} py-4`}>
      <div className="mb-3 flex items-baseline justify-between gap-3 px-5">
        <h2 className="text-base font-medium">{title}</h2>
        {help && <span className="text-xs text-ink/55">{help}</span>}
      </div>
      {pieces.isPending ? (
        <Loading type="carousel" />
      ) : pieces.isError ? (
        <p className="px-5 text-sm text-red-700 dark:text-red-300">{errorMessage(pieces.error)}</p>
      ) : pieces.data.length === 0 ? (
        <p className="px-5 text-sm text-ink/55">
          {t("Nenhuma peça nesta posição ainda.")}{" "}
          <Link href="/pieces/new" className="text-wine underline">
            {t("Cadastrar")}
          </Link>
        </p>
      ) : (
        <ul className="rolagem-horizontal flex gap-2.5 overflow-x-auto px-5 py-2">
          {pieces.data.map((p) => {
            const isCurrent = selected.includes(p.id);
            return (
              <li key={p.id} className="w-24 shrink-0">
                <button
                  type="button"
                  aria-pressed={isCurrent}
                  aria-label={`${p.name ?? t("Peça")}${p.available ? "" : t(" (usada)")}`}
                  onClick={() => onChoose(p)}
                  className={`relative block w-full rounded-2xl ${isCurrent ? "ring-2 ring-wine ring-offset-2 ring-offset-white" : ""}`}
                >
                  <Thumbnail piece={summary(p)} className={`aspect-[4/5] ${p.available ? "" : "opacity-50"}`} />
                  {isCurrent && (
                    <span className="absolute right-1.5 top-1.5 flex h-6 w-6 items-center justify-center rounded-full bg-wine text-on-wine">
                      <CheckIcon width={14} height={14} />
                    </span>
                  )}
                  {!p.available && (
                    <span className="absolute left-1.5 top-1.5 rounded-full bg-card/90 px-2 py-0.5 text-[10px] font-medium">
                      {t("Usada")}
                    </span>
                  )}
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}

function Builder({ initial }: { initial?: Look }) {
  const t = useT();
  const router = useRouter();
  const [choice, setChoice] = useState<ChoiceGroup>(() => fromLook(initial));
  const [onePieceMode, setOnePieceMode] = useState(() => !!fromLook(initial).onlyOne);
  const [saving, setSaving] = useState(false);
  const [name, setName] = useState(initial?.name ?? "");
  const assistantOn = useAssistantActive();
  const lookNames = useLookNames();
  const [chosenOccasions, setChosenOccasions] = useState<number[]>(initial?.occasionIds ?? []);
  const [error, setError] = useState<string | null>(null);
  const occasions = useOccasions();
  const save = useSaveLook();

  const pieces = inOrder(choice);
  const missingText = whatIsMissing(choice, onePieceMode);

  function toggleOnePiece(key: SingleSlot, p: Piece) {
    setChoice((e) => ({ ...e, [key]: e[key]?.id === p.id ? undefined : summary(p) }));
  }

  function toggleAccessory(p: Piece) {
    setChoice((e) => {
      if (e.accessories.some((a) => a.id === p.id)) return { ...e, accessories: e.accessories.filter((a) => a.id !== p.id) };
      if (e.accessories.length >= MAX_ACCESSORIES) return e;
      return { ...e, accessories: [...e.accessories, summary(p)] };
    });
  }

  function switchMode(onlyOne: boolean) {
    setOnePieceMode(onlyOne);
    // RN-02: a one-piece blocks top and bottom; when switching modes, the choice on the other side is dropped.
    setChoice((e) => (onlyOne ? { ...e, top: undefined, base: undefined } : { ...e, onlyOne: undefined }));
  }

  async function confirm() {
    setError(null);
    try {
      const look = await save.mutateAsync({
        id: initial?.id,
        body: { name: name.trim() || undefined, occasionIds: chosenOccasions, pieceIds: pieces.map((p) => p.id) },
      });
      router.push(`/looks/${look.id}`);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const ids = (p?: PieceSummary) => (p ? [p.id] : []);

  return (
    <>
      <div className="flex flex-col gap-3 px-5 pb-4 pt-1">
        <input
          value={name}
          onChange={(e) => setName(e.target.value)}
          maxLength={120}
          aria-label={t("Nome do look")}
          className={INPUT_CLASS}
          placeholder={t("Nome do look (opcional). Ex.: Reunião de segunda")}
        />
        {assistantOn && pieces.length > 1 && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={lookNames.isPending}
              onClick={() => lookNames.mutate(pieces.map((p) => p.id))}
              className="flex items-center gap-2 rounded-full border border-edge bg-card px-4 py-2 text-sm disabled:opacity-60"
            >
              {lookNames.isPending ? <LoaderCircle size={16} className="animate-spin" /> : <Sparkles size={16} />}
              {lookNames.isPending ? t("Pensando…") : t("Sugerir nome com IA")}
            </button>
            {lookNames.data?.names.map((n) => (
              <Chip key={n} active={name === n} onClick={() => setName(n)}>
                {n}
              </Chip>
            ))}
            {lookNames.isError && <ErrorBanner message={errorMessage(lookNames.error)} />}
          </div>
        )}
        {pieces.length > 0 && (
          <div className={`${CARD_CLASS} p-4`}>
            <p className="mb-3 text-sm text-ink/55">{t("Prévia")}</p>
            <div className="mx-auto max-w-[15rem]">
              <Collage items={pieces} />
            </div>
          </div>
        )}

        <div className={`${CARD_CLASS} flex items-center justify-between gap-3 py-2 pl-5 pr-2`}>
          <span className="min-w-0">
            <span className="block text-base">{t("Vestido ou macacão")}</span>
            <span className="block text-xs text-ink/55">{t("Peça única ocupa topo e base")}</span>
          </span>
          <Toggle enabledOn={onePieceMode} onChange={switchMode} label={t("Usar peça única")} />
        </div>

        {onePieceMode ? (
          <Carousel title={t("Peça única")} slot="PECA_UNICA" selected={ids(choice.onlyOne)} onChoose={(p) => toggleOnePiece("onlyOne", p)} />
        ) : (
          <>
            <Carousel title={t("Parte de cima")} slot="TOPO" selected={ids(choice.top)} onChoose={(p) => toggleOnePiece("top", p)} />
            <Carousel title={t("Parte de baixo")} slot="BASE" selected={ids(choice.base)} onChoose={(p) => toggleOnePiece("base", p)} />
          </>
        )}
        <Carousel title={t("Calçado")} slot="CALCADO" selected={ids(choice.footwear)} onChoose={(p) => toggleOnePiece("footwear", p)} />
        <Carousel title={t("Terceira peça")} help={t("opcional")} slot="TERCEIRA_PECA" selected={ids(choice.layer)} onChoose={(p) => toggleOnePiece("layer", p)} />
        <Carousel title={t("Bolsa")} help={t("opcional")} slot="BOLSA" selected={ids(choice.bag)} onChoose={(p) => toggleOnePiece("bag", p)} />
        <Carousel
          title={t("Acessórios")}
          help={t(choice.accessories.length === 1 ? "até {0} · {1} escolhido" : "até {0} · {1} escolhidos", MAX_ACCESSORIES, choice.accessories.length)}
          slot="ACESSORIO"
          selected={choice.accessories.map((a) => a.id)}
          onChoose={toggleAccessory}
        />
        <p className="px-1 text-xs text-ink/55">
          {t("Sem tempo de montar? Toque em Sugerir: o app propõe looks pelas ocasiões e pelo seu gosto de cores.")}
        </p>
      </div>

      <div className="fade-above sticky bottom-(--bar) z-10 mt-4 after:absolute after:inset-x-0 after:top-full after:h-(--bar) after:bg-cream flex items-center gap-3 bg-cream px-5 pb-3 pt-3">
        <p className="min-w-0 flex-1 text-sm text-ink/70">{t(missingText ?? "Look completo")}</p>
        <Button className="min-w-40" disabled={!!missingText} onClick={() => setSaving(true)}>
          <Bookmark />
          {t("Salvar look")}
        </Button>
      </div>

      <Sheet open={saving} onClose={() => setSaving(false)} title={initial ? t("Atualizar look") : t("Salvar look")}>
        <div className="flex flex-col gap-5">
          <div>
            <p className="mb-2 text-sm text-ink/70">{t("Ocasião")}</p>
            <div className="flex flex-wrap gap-2">
              {occasions.data?.map((o) => (
                <Chip
                  key={o.id}
                  active={chosenOccasions.includes(o.id)}
                  onClick={() =>
                    setChosenOccasions((l) => (l.includes(o.id) ? l.filter((x) => x !== o.id) : [...l, o.id]))
                  }
                >
                  {t(o.name)}
                </Chip>
              ))}
            </div>
          </div>
          {error && <ErrorBanner message={error} />}
          <Button onClick={confirm} disabled={save.isPending}>
            <Check />
            {save.isPending ? t("Salvando…") : t("Salvar")}
          </Button>
        </div>
      </Sheet>
    </>
  );
}

function Screen() {
  const t = useT();
  const edit = useSearchParams().get("edit");
  const editId = edit ? Number(edit) : null;
  const look = useLook(editId);

  if (editId !== null) {
    if (look.isPending) return <Loading type="screen" />;
    if (look.isError || !look.data) {
      return (
        <>
          <ScreenHeader title={t("Editar look")} backHref="/looks" />
          <div className="p-5">
            <ErrorBanner message={errorMessage(look.error)} />
          </div>
        </>
      );
    }
    return (
      <>
        <ScreenHeader title={t("Editar look")} backHref={`/looks/${editId}`} />
        <Builder key={look.data.id} initial={look.data} />
      </>
    );
  }

  return (
    <>
      <ScreenHeader
        title={t("Montar")}
        action={
          <div className="flex gap-2">
            <Link href="/looks" className="flex h-11 items-center whitespace-nowrap rounded-full border border-edge bg-card px-4 text-sm">
              {t("Meus looks")}
            </Link>
            <Link href="/suggest" className="flex h-11 items-center whitespace-nowrap rounded-full bg-wine px-4 text-sm font-medium text-on-wine">
              {t("Sugerir")}
            </Link>
          </div>
        }
      />
      <Builder />
    </>
  );
}

export default function BuildPage() {
  return (
    <Suspense fallback={<Loading type="screen" />}>
      <Screen />
    </Suspense>
  );
}
