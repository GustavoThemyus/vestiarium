"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Collage, Thumbnail } from "@/components/collage";
import { Button, ScreenHeader, CARD_CLASS, Loading, Chip, ErrorBanner, Toggle, Sheet, errorMessage } from "@/components/ui";
import { todayForecast } from "@/lib/weather";
import { useCatalog, useOccasions, usePieces, useRefuseLook, useSaveLook, useSuggest } from "@/lib/queries";
import type { ProposedLook, Piece, Suggestion } from "@/lib/types";

function LookTile({
  look,
  index,
  occasionIds,
  onDiscard,
}: {
  look: ProposedLook;
  index: number;
  occasionIds: number[];
  onDiscard: () => void;
}) {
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
    <article className={`${CARD_CLASS} p-2`} aria-label={`Opção ${index + 1}`}>
      <div className="rounded-[1.25rem] bg-cream p-2">
        <Collage items={look.items} />
      </div>
      <div className="flex flex-col gap-3 px-3 pb-3 pt-3">
        <div className="flex items-baseline justify-between gap-3">
          <h2 className="text-base font-medium">Opção {index + 1}</h2>
          <span className="text-sm text-ink/60">{look.score} {look.score === 1 ? "ponto" : "points"}</span>
        </div>

        <p className="text-xs leading-relaxed text-ink/65">
          {look.formality != null && <>Formalidade {look.formality}. </>}
          {look.bandWithoutLayer != null && (
            <>
              Sem a terceira peça: faixa {look.bandWithoutLayer}
              {look.bandWithLayer != null && <>; com ela: faixa {look.bandWithLayer}</>}.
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
          <summary className="flex min-h-11 cursor-pointer items-center text-sm">Por que este look?</summary>
          <ul className="flex flex-col gap-1.5 pb-3 text-xs leading-relaxed text-ink/75">
            {look.reasons.length === 0 ? (
              <li>Você ainda não marcou preferência para estas peças. Ele passou nas regras do dia.</li>
            ) : (
              look.reasons.map((m) => <li key={m}>{m}</li>)
            )}
          </ul>
        </details>

        {error && <ErrorBanner message={error} />}
        <div className="flex gap-2">
          <Button className="flex-1" onClick={saveLook} disabled={save.isPending}>
            {save.isPending ? "Salvando…" : "Salvar look"}
          </Button>
          <Button variant="secondary" onClick={onDiscard}>
            Descartar
          </Button>
        </div>
      </div>
    </article>
  );
}

function PickPiece({ open, onDismiss, onPick }: { open: boolean; onDismiss: () => void; onPick: (p: Piece) => void }) {
  const pieces = usePieces({ available: true });
  const items = pieces.data?.pages.flatMap((p) => p.items) ?? [];
  return (
    <Sheet open={open} onClose={onDismiss} title="Fixar uma peça">
      {pieces.isPending ? (
        <Loading />
      ) : items.length === 0 ? (
        <p className="text-sm text-ink/60">Nenhuma peça disponível.</p>
      ) : (
        <div className="flex flex-col gap-3">
          <ul className="grid grid-cols-3 gap-2.5">
            {items.map((p) => (
              <li key={p.id}>
                <button type="button" onClick={() => onPick(p)} className="block w-full" aria-label={p.name ?? "Peça"}>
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
              {pieces.isFetchingNextPage ? "Carregando…" : "Ver mais"}
            </Button>
          )}
        </div>
      )}
    </Sheet>
  );
}

export default function SuggestPage() {
  const occasions = useOccasions();
  const categories = useCatalog("categories");
  const suggest = useSuggest();
  const refuse = useRefuseLook();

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

  const toggle = (list: number[], id: number) => (list.includes(id) ? list.filter((x) => x !== id) : [...list, id]);

  async function generate() {
    setError(null);
    setWeatherNotice(null);
    let forecast: { maxTemp: number; minTemp: number } | null = null;
    if (weather) {
      try {
        forecast = await todayForecast();
      } catch (e) {
        setWeatherNotice(`${e instanceof Error ? e.message : "Sem previsão."} Sugeri sem considerar o clima.`);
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
      <ScreenHeader title="Sugerir looks" backHref="/montar" />
      <div className="flex flex-col gap-3 px-5 pb-8 pt-1">
        <section aria-label="Ocasião" className={`${CARD_CLASS} flex flex-col gap-3 p-5`}>
          <h2 className="text-base font-medium">Para quando?</h2>
          {occasions.isPending ? (
            <Loading type="chips" />
          ) : (
            <div className="flex flex-wrap gap-2">
              {occasions.data?.map((o) => (
                <Chip key={o.id} active={chosenOnes.includes(o.id)} onClick={() => setChosen((l) => toggle(l, o.id))}>
                  {o.name}
                </Chip>
              ))}
            </div>
          )}
          <p className="text-xs leading-relaxed text-ink/55">
            {chosenOnes.length > 1
              ? "Com mais de uma ocasião, só aparece look que atende todas ao mesmo tempo."
              : "Só entram peças disponíveis, que respeitam o dress code da ocasião e o seu gosto de cores."}
          </p>
        </section>

        <details className={`${CARD_CLASS} px-5`}>
          <summary className="flex h-14 cursor-pointer items-center text-base font-medium">Ajustes (opcional)</summary>
          <div className="flex flex-col gap-5 pb-5">
            <div className="flex items-center justify-between gap-3">
              <span className="text-base">Exigir terceira peça</span>
              <Toggle enabledOn={layer} onChange={setLayer} label="Exigir terceira peça" />
            </div>

            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between gap-3">
                <span className="text-base">Incluir acessórios</span>
                <Toggle enabledOn={accessories} onChange={setAccessories} label="Incluir acessórios" />
              </div>
              <p className="text-xs leading-relaxed text-ink/55">Completa o look com até 2 acessórios que combinam. Desligado, só entra o que você fixar.</p>
            </div>

            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between gap-3">
                <span className="text-base">Considerar o clima de hoje</span>
                <Toggle enabledOn={weather} onChange={setWeather} label="Considerar o clima de hoje" />
              </div>
              <p className="text-xs leading-relaxed text-ink/55">
                Usa a previsão do dia (Open-Meteo) pela sua localização aproximada. Calor tira peça pesada; frio pede terceira peça.
              </p>
            </div>

            <div className="flex flex-col gap-2">
              <h3 className="text-sm text-ink/70">Fixar uma peça</h3>
              {pinnedOne ? (
                <div className="flex items-center gap-3">
                  <Thumbnail
                    piece={{ id: pinnedOne.id, name: pinnedOne.name, slot: pinnedOne.slot, categoryId: pinnedOne.categoryId, primaryColorId: pinnedOne.primaryColorId, photoUrl: pinnedOne.photoUrl ?? null, available: pinnedOne.available }}
                    className="h-16 w-14 shrink-0"
                  />
                  <span className="min-w-0 flex-1 truncate text-sm">{pinnedOne.name ?? "Peça escolhida"}</span>
                  <Button variant="ghost" size="small" onClick={() => setPinned(null)}>
                    Tirar
                  </Button>
                </div>
              ) : (
                <Button variant="secondary" onClick={() => setPicking(true)}>
                  Escolher peça
                </Button>
              )}
            </div>

            <div className="flex flex-col gap-2">
              <h3 className="text-sm text-ink/70">Sem estas categorias</h3>
              <div className="flex flex-wrap gap-2">
                {categories.data?.map((c) => (
                  <Chip key={c.id} active={withoutCategories.includes(c.id)} onClick={() => setWithoutCategories((l) => toggle(l, c.id))}>
                    {c.name}
                  </Chip>
                ))}
              </div>
            </div>
          </div>
        </details>

        <Button onClick={generate} disabled={chosenOnes.length === 0 || suggest.isPending}>
          {suggest.isPending ? "Pensando…" : result ? "Gerar outras opções" : "Sugerir looks"}
        </Button>
        {chosenOnes.length === 0 && <p className="px-1 text-xs text-ink/55">Escolha ao menos uma ocasião.</p>}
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
                <h2 className="text-base font-medium">Nenhum look desta vez</h2>
                <ul className="flex flex-col gap-1.5 text-sm text-ink/70">
                  {result.notices.map((a) => (
                    <li key={a}>{a}</li>
                  ))}
                </ul>
              </div>
            ) : (
              result.looks.map((l, i) => (
                <LookTile
                  key={l.items.map((p) => p.id).join("-")}
                  look={l}
                  index={i}
                  occasionIds={chosenOnes}
                  onDiscard={() => discard(i)}
                />
              ))
            )}
            {result.looks.length > 0 && (
              <p className="px-1 text-xs leading-relaxed text-ink/55">
                Descartar ensina o app: combinações de cor que você recusa perdem pontos nas próximas sugestões.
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
