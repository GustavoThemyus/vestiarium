"use client";

import { useState } from "react";
import { Button, ScreenHeader, CARD_CLASS, INPUT_CLASS, Field, Loading, ErrorBanner, errorMessage } from "@/components/ui";
import { TrashIcon } from "@/components/icons";
import { useCatalog, useMarkPreference, usePreferences, useRemovePreference } from "@/lib/queries";
import type { CatalogItem, ColorPreference, Verdict } from "@/lib/types";

/** How many confirmations the app waits for before treating a pair as your taste (mirrors the backend). */
const CONFIRMACOES = 3;

function Dot({ color }: { color?: CatalogItem }) {
  return (
    <span
      aria-hidden
      className="inline-block h-6 w-6 shrink-0 rounded-full border border-black/10"
      style={{ backgroundColor: color?.hex ?? "#e5e5e5" }}
    />
  );
}

function Pair({ a, b }: { a?: CatalogItem; b?: CatalogItem }) {
  return (
    <div className="flex min-w-0 items-center gap-3">
      <span className="flex shrink-0 -space-x-2">
        <Dot color={a} />
        <Dot color={b} />
      </span>
      <span className="min-w-0 truncate text-base">
        {a?.name ?? "Cor removida"} e {b?.name ?? "cor removida"}
      </span>
    </div>
  );
}

function PreferenceRow({
  p,
  colors,
  onClear,
  deleting,
}: {
  p: ColorPreference;
  colors: Map<number, CatalogItem>;
  onClear: () => void;
  deleting: boolean;
}) {
  const learned = p.origin === "APRENDIDA";
  return (
    <li className="flex items-center gap-3 py-3">
      <div className="min-w-0 flex-1">
        <Pair a={colors.get(p.colorAId)} b={colors.get(p.colorBId)} />
        <p className="mt-1 pl-[3.75rem] text-xs text-ink/55">
          {learned ? `O app aprendeu: você usou junto ${p.weight} vezes` : "Você marcou"}
        </p>
      </div>
      <button
        type="button"
        onClick={onClear}
        disabled={deleting}
        aria-label={`Apagar a preferência ${colors.get(p.colorAId)?.name ?? ""} e ${colors.get(p.colorBId)?.name ?? ""}`}
        className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-ink/60 active:bg-line/50 disabled:opacity-50"
      >
        <TrashIcon width={20} height={20} />
      </button>
    </li>
  );
}

export default function PreferencesPage() {
  const preferences = usePreferences();
  const colors = useCatalog("colors");
  const markAs = useMarkPreference();
  const removeItem = useRemovePreference();

  const [colorA, setColorA] = useState("");
  const [colorB, setColorB] = useState("");
  const [error, setError] = useState<string | null>(null);

  const byId = new Map((colors.data ?? []).map((c) => [c.id, c]));

  async function save(verdict: Verdict) {
    setError(null);
    try {
      await markAs.mutateAsync({ colorAId: Number(colorA), colorBId: Number(colorB), verdict });
      setColorA("");
      setColorB("");
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  async function destroy(id: number) {
    setError(null);
    try {
      await removeItem.mutateAsync(id);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const list = preferences.data?.preferences ?? [];
  const matching = list.filter((p) => p.verdict === "COMBINA");
  const clashing = list.filter((p) => p.verdict === "NAO_COMBINA");
  const note = preferences.data?.underObservation ?? [];
  const canSave = colorA !== "" && colorB !== "" && colorA !== colorB && !markAs.isPending;

  return (
    <>
      <ScreenHeader title="Seu gosto de cores" backHref="/mais" />
      <div className="flex flex-col gap-3 px-5 pb-8 pt-1">
        <p className={`${CARD_CLASS} p-5 text-sm leading-relaxed text-ink/75`}>
          O app não usa inteligência artificial: ele conta. Cada look que você usa soma 1 às combinações de cor dele, e com {CONFIRMACOES}{" "}
          usos a combinação vira gosto seu. Recusar uma sugestão tira 1. O que você marca aqui vale sempre e nunca é trocado sozinho.
        </p>

        <section aria-label="Marcar uma combinação" className={`${CARD_CLASS} flex flex-col gap-4 p-5`}>
          <h2 className="text-base font-medium">Marcar uma combinação</h2>
          <Field label="Primeira cor">
            <select className={INPUT_CLASS} value={colorA} onChange={(e) => setColorA(e.target.value)}>
              <option value="">Escolha…</option>
              {colors.data?.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Segunda cor">
            <select className={INPUT_CLASS} value={colorB} onChange={(e) => setColorB(e.target.value)}>
              <option value="">Escolha…</option>
              {colors.data
                ?.filter((c) => String(c.id) !== colorA)
                .map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
            </select>
          </Field>
          <div className="flex gap-2">
            <Button className="flex-1" disabled={!canSave} onClick={() => save("COMBINA")}>
              Combina
            </Button>
            <Button className="flex-1" variant="secondary" disabled={!canSave} onClick={() => save("NAO_COMBINA")}>
              Não combina
            </Button>
          </div>
          <p className="text-xs leading-relaxed text-ink/55">
            “Não combina” tira o look da sugestão. Se a dupla já existir, a nova escolha troca a antiga.
          </p>
        </section>

        {error && <ErrorBanner message={error} />}

        {preferences.isPending ? (
          <Loading />
        ) : preferences.isError ? (
          <ErrorBanner message={errorMessage(preferences.error)} />
        ) : (
          <>
            <section aria-label="Combinam" className={`${CARD_CLASS} px-5 py-3`}>
              <h2 className="pt-2 text-base font-medium">Combinam ({matching.length})</h2>
              {matching.length === 0 ? (
                <p className="py-3 text-sm text-ink/55">Nada ainda. Use looks ou marque acima.</p>
              ) : (
                <ul className="divide-y divide-line">
                  {matching.map((p) => (
                    <PreferenceRow key={p.id} p={p} colors={byId} onClear={() => destroy(p.id)} deleting={removeItem.isPending} />
                  ))}
                </ul>
              )}
            </section>

            <section aria-label="Não combinam" className={`${CARD_CLASS} px-5 py-3`}>
              <h2 className="pt-2 text-base font-medium">Não combinam ({clashing.length})</h2>
              {clashing.length === 0 ? (
                <p className="py-3 text-sm text-ink/55">Nenhuma.</p>
              ) : (
                <ul className="divide-y divide-line">
                  {clashing.map((p) => (
                    <PreferenceRow key={p.id} p={p} colors={byId} onClear={() => destroy(p.id)} deleting={removeItem.isPending} />
                  ))}
                </ul>
              )}
            </section>

            <section aria-label="Em observação" className={`${CARD_CLASS} px-5 py-3`}>
              <h2 className="pt-2 text-base font-medium">Em observação ({note.length})</h2>
              <p className="pb-1 pt-1 text-xs leading-relaxed text-ink/55">
                Combinações que o app está contando, mas que ainda não viraram gosto seu.
              </p>
              {note.length === 0 ? (
                <p className="py-3 text-sm text-ink/55">Nada por enquanto.</p>
              ) : (
                <ul className="divide-y divide-line">
                  {note.map((o) => (
                    <li key={`${o.colorAId}-${o.colorBId}`} className="py-3">
                      <Pair a={byId.get(o.colorAId)} b={byId.get(o.colorBId)} />
                      <p className="mt-1 pl-[3.75rem] text-xs text-ink/55">
                        {o.weight > 0
                          ? `Usada junto ${o.weight} de ${CONFIRMACOES} vezes`
                          : o.weight === -1
                            ? "Recusada 1 vez"
                            : `Recusada ${-o.weight} vezes: perde 1 ponto nas sugestões`}
                      </p>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </>
        )}
      </div>
    </>
  );
}
