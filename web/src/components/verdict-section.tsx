"use client";

import { ArrowLeftRight, ChevronDown, Plus, ThumbsDown, ThumbsUp } from "lucide-react";
import { useState } from "react";
import { Thumbnail } from "@/components/collage";
import { CloseIcon } from "@/components/icons";
import { Button, CARD_CLASS, Loading, ErrorBanner, Sheet, errorMessage } from "@/components/ui";
import { usePieces, useRegisterVerdict, useRemoveVerdict, useVerdicts } from "@/lib/queries";
import type { Piece, PieceSummary, Verdict } from "@/lib/types";
import { useT } from "@/lib/i18n";

const LABEL: Record<Verdict, string> = { COMBINA: "Combina", NAO_COMBINA: "Não combina" };

function toSummary(p: Piece): PieceSummary {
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

/** RF-21: what the user decides about a pair of pieces. Piece against piece beats the color rule (RN-21). */
export function VerdictSection({ pieceId }: { pieceId: number }) {
  const t = useT();
  const verdicts = useVerdicts(pieceId);
  const register = useRegisterVerdict();
  const removeItem = useRemoveVerdict();
  const [open, setAberto] = useState(false);
  const [other, setOther] = useState<Piece | null>(null);
  const [error, setError] = useState<string | null>(null);
  const pieces = usePieces({});

  const all = (pieces.data?.pages.flatMap((p) => p.items) ?? []).filter((p) => p.id !== pieceId);
  const alreadyRegistered = new Set(
    verdicts.data?.map((v) => (v.pieceA.id === pieceId ? v.pieceB.id : v.pieceA.id)) ?? [],
  );

  function close() {
    setAberto(false);
    setOther(null);
    setError(null);
  }

  async function choose(verdict: Verdict) {
    if (!other) return;
    setError(null);
    try {
      await register.mutateAsync({ pieceAId: pieceId, pieceBId: other.id, verdict });
      close();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <section aria-label={t("Combinações")} className={`${CARD_CLASS} p-5`}>
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="text-base font-medium">{t("Combina com…")}</h2>
        <Button size="small" variant="secondary" onClick={() => setAberto(true)}>
          <Plus />
          {t("Registrar")}
        </Button>
      </div>
      {verdicts.isPending ? (
        <Loading type="rows" />
      ) : verdicts.isError ? (
        <ErrorBanner message={errorMessage(verdicts.error)} />
      ) : verdicts.data.length === 0 ? (
        <p className="text-sm text-ink/55">
          {t("Nenhum par registrado. Diga o que combina ou não com esta peça e as sugestões passam a respeitar.")}
        </p>
      ) : (
        <ul className="flex flex-col gap-2">
          {verdicts.data.map((v) => {
            const pair = v.pieceA.id === pieceId ? v.pieceB : v.pieceA;
            return (
              <li key={v.id} className="flex items-center gap-3">
                <Thumbnail piece={pair} className="h-12 w-12 shrink-0" />
                <span className="min-w-0 flex-1 truncate text-sm">{pair.name ?? t("Peça")}</span>
                <span
                  className={`shrink-0 rounded-full px-3 py-1 text-xs font-medium ${
                    v.verdict === "COMBINA" ? "bg-green-50 dark:bg-green-950/50 text-green-800 dark:text-green-200" : "bg-red-50 dark:bg-red-950/50 text-red-700 dark:text-red-300"
                  }`}
                >
                  {t(LABEL[v.verdict])}
                </span>
                <button
                  type="button"
                  aria-label={t("Apagar veredito")}
                  disabled={removeItem.isPending}
                  onClick={() => removeItem.mutate(v.id)}
                  className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-cream"
                >
                  <CloseIcon width={16} height={16} />
                </button>
              </li>
            );
          })}
        </ul>
      )}

      <Sheet open={open} onClose={close} title={other ? t("Combina ou não?") : t("Escolher a outra peça")}>
        {other ? (
          <div className="flex flex-col gap-4">
            <div className="mx-auto w-32">
              <Thumbnail piece={toSummary(other)} className="aspect-[4/5]" />
            </div>
            {error && <ErrorBanner message={error} />}
            <div className="flex gap-2">
              <Button className="flex-1 !gap-1.5 !px-2" disabled={register.isPending} onClick={() => choose("COMBINA")}>
                <ThumbsUp />
                {t("Combina")}
              </Button>
              <Button variant="secondary" className="flex-1 !gap-1.5 !px-2" disabled={register.isPending} onClick={() => choose("NAO_COMBINA")}>
                <ThumbsDown />
                {t("Não combina")}
              </Button>
            </div>
            <Button variant="ghost" onClick={() => setOther(null)}>
              <ArrowLeftRight />
              {t("Escolher outra peça")}
            </Button>
          </div>
        ) : pieces.isPending ? (
          <Loading />
        ) : all.length === 0 ? (
          <p className="py-6 text-center text-sm text-ink/55">{t("Cadastre mais peças para registrar combinações.")}</p>
        ) : (
          <>
            <ul className="grid grid-cols-3 gap-2.5">
              {all.map((p) => (
                <li key={p.id}>
                  <button type="button" onClick={() => setOther(p)} className="relative block w-full" aria-label={p.name ?? t("Peça")}>
                    <Thumbnail piece={toSummary(p)} className="aspect-[4/5]" label />
                    {alreadyRegistered.has(p.id) && (
                      <span className="absolute left-1.5 top-1.5 rounded-full bg-card/90 px-2 py-0.5 text-[10px] font-medium">
                        {t("Registrado")}
                      </span>
                    )}
                  </button>
                </li>
              ))}
            </ul>
            {pieces.hasNextPage && (
              <Button variant="secondary" className="mt-4 w-full" disabled={pieces.isFetchingNextPage} onClick={() => pieces.fetchNextPage()}>
                <ChevronDown />
                {t("Mostrar mais")}
              </Button>
            )}
          </>
        )}
      </Sheet>
    </section>
  );
}
