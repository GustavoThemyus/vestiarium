"use client";

import { Bookmark, ChevronDown, Lightbulb, LoaderCircle, Pin, Shuffle, Sparkles, ThumbsDown, X } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Collage, Thumbnail } from "@/components/collage";
import { Button, ScreenHeader, CARD_CLASS, Loading, Chip, ErrorBanner, Toggle, Sheet, errorMessage } from "@/components/ui";
import { todayForecast } from "@/lib/weather";
import { useCatalog, useOccasions, usePieces, useRefuseLook, useSaveLook, useSuggest } from "@/lib/queries";
import type { ProposedLook, Piece, Suggestion } from "@/lib/types";
import { useT } from "@/lib/i18n";
import { useAssistantActive, useRankLooks } from "@/lib/assistant";
import { ApiError } from "@/lib/api";

function LookTile({
  look,
  index,
  occasionIds,
  aiReason,
  onDiscard,
}: {
  look: ProposedLook;
  index: number;
  occasionIds: number[];
  aiReason?: string;
  onDiscard: () => void;
}) {
  const t = useT();
  const router = useRouter();
  const save = useSaveLook();
  const [error, setError] = useState<string | null>(null);

  async function saveLook() {
    setError(null);
    try {
      const saved = await save.mutateAsync({ body: { occasionIds, pieceIds: look.items.map((p) => p.id) } });
      router.push(`/looks/${saved.id}`);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <article className={`${CARD_CLASS} p-2`} aria-label={t("Opção {0}", index + 1)}>
      <div className="rounded-[1.25rem] bg-cream p-2">
        <Collage items={look.items} />
      </div>
      <div className="flex flex-col gap-3 px-3 pb-3 pt-3">
        <div className="flex items-baseline justify-between gap-3">
          <h2 className="text-base font-medium">{t("Opção")}{" "}{index + 1}</h2>
          <span className="text-sm text-ink/60">{look.score === 1 ? t("1 ponto") : t("{0} pontos", look.score)}</span>
        </div>

        {aiReason && (
          <p className="flex items-start gap-2 rounded-2xl bg-cream px-3 py-2 text-xs leading-relaxed">
            <Sparkles size={14} aria-hidden className="mt-0.5 shrink-0" />
            {aiReason}
          </p>
        )}

        <p className="text-xs leading-relaxed text-ink/65">
          {look.formality != null && <>{t("Formalidade")}{" "}{look.formality}. </>}
          {look.bandWithoutLayer != null && (
            <>
              {t("Sem a terceira peça: faixa")}{" "}{look.bandWithoutLayer}
              {look.bandWithLayer != null && <>{t("; com ela: faixa")}{" "}{look.bandWithLayer}</>}.
            </>
          )}
        </p>

        {look.warnings.length > 0 && (
          <ul role="status" className="flex flex-col gap-1 rounded-2xl bg-amber-50 dark:bg-amber-950/50 px-4 py-3 text-xs text-amber-900 dark:text-amber-100">
            {look.warnings.map((a) => (
              <li key={a}>{a}</li>
            ))}
          </ul>
        )}

        <details className="rounded-2xl bg-cream px-4">
          <summary className="flex min-h-11 cursor-pointer items-center text-sm">{t("Por que este look?")}</summary>
          <ul className="flex flex-col gap-1.5 pb-3 text-xs leading-relaxed text-ink/75">
            {look.reasons.length === 0 ? (
              <li>{t("Você ainda não marcou preferência para estas peças. Ele passou nas regras do dia.")}</li>
            ) : (
              look.reasons.map((m) => <li key={m}>{m}</li>)
            )}
          </ul>
        </details>

        {error && <ErrorBanner message={error} />}
        <div className="flex gap-2">
          <Button className="flex-1" onClick={saveLook} disabled={save.isPending}>
            <Bookmark />
            {save.isPending ? t("Salvando…") : t("Salvar look")}
          </Button>
          <Button variant="secondary" onClick={onDiscard}>
            <ThumbsDown />
            {t("Descartar")}
          </Button>
        </div>
      </div>
    </article>
  );
}

function PickPiece({ open, onDismiss, onPick }: { open: boolean; onDismiss: () => void; onPick: (p: Piece) => void }) {
  const t = useT();
  const pieces = usePieces({ available: true });
  const items = pieces.data?.pages.flatMap((p) => p.items) ?? [];
  return (
    <Sheet open={open} onClose={onDismiss} title={t("Fixar uma peça")}>
      {pieces.isPending ? (
        <Loading />
      ) : items.length === 0 ? (
        <p className="text-sm text-ink/60">{t("Nenhuma peça disponível.")}</p>
      ) : (
        <div className="flex flex-col gap-3">
          <ul className="grid grid-cols-3 gap-2.5">
            {items.map((p) => (
              <li key={p.id}>
                <button type="button" onClick={() => onPick(p)} className="block w-full" aria-label={p.name ?? t("Peça")}>
                  <Thumbnail
                    piece={{ id: p.id, name: p.name, slot: p.slot, categoryId: p.categoryId, primaryColorId: p.primaryColorId, photoUrl: p.photoUrl ?? null, available: p.available }}
                    className="aspect-[4/5]"
                    label
                  />
                </button>
              </li>
            ))}
          </ul>
          {pieces.hasNextPage && (
            <Button variant="secondary" onClick={() => pieces.fetchNextPage()} disabled={pieces.isFetchingNextPage}>
              <ChevronDown />
              {pieces.isFetchingNextPage ? t("Carregando…") : t("Ver mais")}
            </Button>
          )}
        </div>
      )}
    </Sheet>
  );
}

export default function SuggestPage() {
  const t = useT();
  const occasions = useOccasions();
  const categories = useCatalog("categories");
  const suggest = useSuggest();
  const refuse = useRefuseLook();
  const assistantOn = useAssistantActive();
  const rank = useRankLooks();
  const [reasons, setReasons] = useState<Record<string, string>>({});
  const [rankError, setRankError] = useState<{ message: string; noTaste: boolean } | null>(null);

  const [chosenOnes, setChosen] = useState<number[]>([]);
  const [layer, setLayer] = useState(false);
  const [withoutCategories, setWithoutCategories] = useState<number[]>([]);
  const [accessories, setAccessories] = useState(true);
  const [weather, setWeather] = useState(false);
  const [weatherNotice, setWeatherNotice] = useState<string | null>(null);
  const [pinnedOne, setPinned] = useState<Piece | null>(null);
  const [picking, setPicking] = useState(false);
  const [result, setResult] = useState<Suggestion | null>(null);
  const [error, setError] = useState<string | null>(null);

  const lookKey = (l: ProposedLook) => l.items.map((p) => p.id).join("-");
  const toggle = (list: number[], id: number) => (list.includes(id) ? list.filter((x) => x !== id) : [...list, id]);

  async function orderByTaste() {
    if (!result) return;
    setRankError(null);
    try {
      const r = await rank.mutateAsync(result.looks.map((l) => l.items.map((p) => p.id)));
      const news = r.order.map((o) => result.looks[o.index]);
      setReasons(Object.fromEntries(r.order.map((o) => [lookKey(result.looks[o.index]), o.reason])));
      setResult({ ...result, looks: news });
    } catch (e) {
      setRankError({ message: errorMessage(e), noTaste: e instanceof ApiError && e.code === "NO_TASTE" });
    }
  }

  async function generate() {
    setError(null);
    setReasons({});
    setRankError(null);
    setWeatherNotice(null);
    let forecast: { maxTemp: number; minTemp: number } | null = null;
    if (weather) {
      try {
        forecast = await todayForecast();
      } catch (e) {
        setWeatherNotice(t("{0} Sugeri sem considerar o clima.", e instanceof Error ? e.message : t("Sem previsão.")));
      }
    }
    try {
      setResult(
        await suggest.mutateAsync({
          occasionIds: chosenOnes,
          maxTemperatureC: forecast?.maxTemp,
          minTemperatureC: forecast?.minTemp,
          pinnedPieceIds: pinnedOne ? [pinnedOne.id] : undefined,
          excludedCategoryIds: withoutCategories.length ? withoutCategories : undefined,
          requireLayer: layer || undefined,
          includeAccessories: accessories ? undefined : false,
        }),
      );
    } catch (e) {
      setResult(null);
      setError(errorMessage(e));
    }
  }

  // RN-22: dismissing also teaches: the color combinations of the refused look lose 1 in the count
  const discard = (i: number) => {
    const look = result?.looks[i];
    if (look) refuse.mutate(look.items.map((p) => p.id));
    setResult((r) => (r ? { ...r, looks: r.looks.filter((_, j) => j !== i) } : r));
  };

  return (
    <>
      <ScreenHeader title={t("Sugerir looks")} backHref="/build" />
      <div className="flex flex-col gap-3 px-5 pb-8 pt-1">
        <section aria-label={t("Ocasião")} className={`${CARD_CLASS} flex flex-col gap-3 p-5`}>
          <h2 className="text-base font-medium">{t("Para quando?")}</h2>
          {occasions.isPending ? (
            <Loading type="chips" />
          ) : (
            <div className="flex flex-wrap gap-2">
              {occasions.data?.map((o) => (
                <Chip key={o.id} active={chosenOnes.includes(o.id)} onClick={() => setChosen((l) => toggle(l, o.id))}>
                  {t(o.name)}
                </Chip>
              ))}
            </div>
          )}
          <p className="text-xs leading-relaxed text-ink/55">
            {chosenOnes.length > 1
              ? t("Com mais de uma ocasião, só aparece look que atende todas ao mesmo tempo.")
              : t("Só entram peças disponíveis, que respeitam o dress code da ocasião e o seu gosto de cores.")}
          </p>
        </section>

        <details className={`${CARD_CLASS} px-5`}>
          <summary className="flex h-14 cursor-pointer items-center text-base font-medium">{t("Ajustes (opcional)")}</summary>
          <div className="flex flex-col gap-5 pb-5">
            <div className="flex items-center justify-between gap-3">
              <span className="text-base">{t("Exigir terceira peça")}</span>
              <Toggle enabledOn={layer} onChange={setLayer} label={t("Exigir terceira peça")} />
            </div>

            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between gap-3">
                <span className="text-base">{t("Incluir acessórios")}</span>
                <Toggle enabledOn={accessories} onChange={setAccessories} label={t("Incluir acessórios")} />
              </div>
              <p className="text-xs leading-relaxed text-ink/55">{t("Completa o look com até 2 acessórios que combinam. Desligado, só entra o que você fixar.")}</p>
            </div>

            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between gap-3">
                <span className="text-base">{t("Considerar o clima de hoje")}</span>
                <Toggle enabledOn={weather} onChange={setWeather} label={t("Considerar o clima de hoje")} />
              </div>
              <p className="text-xs leading-relaxed text-ink/55">
                {t("Usa a previsão do dia (Open-Meteo) pela sua localização aproximada. Calor tira peça pesada; frio pede terceira peça.")}
              </p>
            </div>

            <div className="flex flex-col gap-2">
              <h3 className="text-sm text-ink/70">{t("Fixar uma peça")}</h3>
              {pinnedOne ? (
                <div className="flex items-center gap-3">
                  <Thumbnail
                    piece={{ id: pinnedOne.id, name: pinnedOne.name, slot: pinnedOne.slot, categoryId: pinnedOne.categoryId, primaryColorId: pinnedOne.primaryColorId, photoUrl: pinnedOne.photoUrl ?? null, available: pinnedOne.available }}
                    className="h-16 w-14 shrink-0"
                  />
                  <span className="min-w-0 flex-1 truncate text-sm">{pinnedOne.name ?? t("Peça escolhida")}</span>
                  <Button variant="ghost" size="small" onClick={() => setPinned(null)}>
                    <X />
                    {t("Tirar")}
                  </Button>
                </div>
              ) : (
                <Button variant="secondary" onClick={() => setPicking(true)}>
                  <Pin />
                  {t("Escolher peça")}
                </Button>
              )}
            </div>

            <div className="flex flex-col gap-2">
              <h3 className="text-sm text-ink/70">{t("Sem estas categorias")}</h3>
              <div className="flex flex-wrap gap-2">
                {categories.data?.map((c) => (
                  <Chip key={c.id} active={withoutCategories.includes(c.id)} onClick={() => setWithoutCategories((l) => toggle(l, c.id))}>
                    {t(c.name)}
                  </Chip>
                ))}
              </div>
            </div>
          </div>
        </details>

        <Button onClick={generate} disabled={chosenOnes.length === 0 || suggest.isPending}>
          {suggest.isPending ? <LoaderCircle className="animate-spin" /> : result ? <Shuffle /> : <Lightbulb />}
          {suggest.isPending ? t("Pensando…") : result ? t("Gerar outras opções") : t("Sugerir looks")}
        </Button>
        {chosenOnes.length === 0 && <p className="px-1 text-xs text-ink/55">{t("Escolha ao menos uma ocasião.")}</p>}
        {error && <ErrorBanner message={error} />}
        {weatherNotice && (
          <p role="status" className="rounded-2xl bg-amber-50 dark:bg-amber-950/50 px-4 py-3 text-xs text-amber-900 dark:text-amber-100">
            {weatherNotice}
          </p>
        )}

        {result && (
          <div className="flex flex-col gap-3" aria-live="polite">
            {result.weather && <p className="px-1 text-xs leading-relaxed text-ink/65">{result.weather}.</p>}
            {result.looks.length === 0 ? (
              <div className={`${CARD_CLASS} flex flex-col gap-2 p-5`}>
                <h2 className="text-base font-medium">{t("Nenhum look desta vez")}</h2>
                <ul className="flex flex-col gap-1.5 text-sm text-ink/70">
                  {result.notices.map((a) => (
                    <li key={a}>{a}</li>
                  ))}
                </ul>
              </div>
            ) : (
              result.looks.map((l, i) => (
                <LookTile
                  key={lookKey(l)}
                  look={l}
                  index={i}
                  occasionIds={chosenOnes}
                  aiReason={reasons[lookKey(l)]}
                  onDiscard={() => discard(i)}
                />
              ))
            )}
            {assistantOn && result.looks.length > 1 && (
              <div className="flex flex-col gap-2">
                <Button variant="secondary" disabled={rank.isPending} onClick={orderByTaste}>
                  {rank.isPending ? <LoaderCircle className="animate-spin" /> : <Sparkles />}
                  {t("Ordenar pelo meu gosto (IA)")}
                </Button>
                {rankError && <ErrorBanner message={rankError.message} />}
                {rankError?.noTaste && (
                  <Link href="/taste" className="flex h-11 items-center justify-center gap-2 rounded-full border border-edge bg-card text-sm">
                    <Sparkles size={18} />
                    {t("Treinar a IA")}
                  </Link>
                )}
              </div>
            )}
            {result.looks.length > 0 && (
              <p className="px-1 text-xs leading-relaxed text-ink/55">
                {t("Descartar ensina o app: combinações de cor que você recusa perdem pontos nas próximas sugestões.")}
              </p>
            )}
          </div>
        )}
      </div>
      <PickPiece
        open={picking}
        onDismiss={() => setPicking(false)}
        onPick={(p) => {
          setPinned(p);
          setPicking(false);
        }}
      />
    </>
  );
}
