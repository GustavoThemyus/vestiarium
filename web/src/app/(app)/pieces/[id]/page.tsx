"use client";

import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { PieceForm } from "@/components/piece-form";
import { VerdictSection } from "@/components/verdict-section";
import { ApiError } from "@/lib/api";
import { Button, ScreenHeader, Loading, Chip, ErrorBanner, errorMessage } from "@/components/ui";
import { useCatalog, useAvailability, useTags, useDeletePiece, usePiece } from "@/lib/queries";
import { SLOT_LABEL } from "@/lib/types";

function Row({ label, value }: { label: string; value?: string | number | null }) {
  if (value === null || value === undefined || value === "") return null;
  return (
    <div className="flex justify-between gap-4 border-b border-line/70 py-3.5 text-sm last:border-0">
      <dt className="text-ink/55">{label}</dt>
      <dd className="text-right font-medium">{value}</dd>
    </div>
  );
}

export default function PieceDetail() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const pieceId = Number(id);
  const piece = usePiece(pieceId);
  const categories = useCatalog("categories", true);
  const colors = useCatalog("colors", true);
  const patterns = useCatalog("patterns", true);
  const fabrics = useCatalog("fabrics", true);
  const sleeves = useCatalog("sleeve-lengths", true);
  const tags = useTags();
  const availability = useAvailability();
  const remove = useDeletePiece();
  const [editingItem, setEditing] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [inLooks, setInLooks] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (piece.isPending) return <Loading type="screen" />;
  if (piece.isError || !piece.data) {
    return (
      <>
        <ScreenHeader title="Peça" backHref="/pecas" />
        <div className="p-5">
          <ErrorBanner message={errorMessage(piece.error)} />
        </div>
      </>
    );
  }

  const p = piece.data;
  const name = (list: { id: number; name: string }[] | undefined, target: number | null) =>
    target ? list?.find((x) => x.id === target)?.name : undefined;
  const primaryColor = colors.data?.find((c) => c.id === p.primaryColorId);

  if (editingItem) {
    return (
      <>
        <ScreenHeader title="Editar peça" backHref={`/pieces/${p.id}`} />
        <PieceForm piece={p} />
      </>
    );
  }

  async function toggleUse() {
    setError(null);
    try {
      await availability.mutateAsync({ id: p.id, available: !p.available });
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  /**
   * RF-08 / RN-26: if the piece is in looks, the server asks for confirmation and leaves those looks incomplete.
   */
  async function destroy(confirm = false) {
    setError(null);
    try {
      await remove.mutateAsync({ id: p.id, confirm });
      router.replace("/pieces");
    } catch (e) {
      if (e instanceof ApiError && e.code === "PIECE_IN_LOOKS") setInLooks(e.message);
      else setError(errorMessage(e));
    }
  }

  return (
    <>
      <ScreenHeader title={name(categories.data, p.categoryId) ?? "Peça"} backHref="/pecas" />
      <div className="flex flex-col gap-5 px-5 py-2">
        <div className="glass rounded-3xl bg-card p-2">
          <div
            className="relative flex aspect-[4/5] w-full items-center justify-center overflow-hidden rounded-[1.25rem] ring-1 ring-inset ring-black/10"
            style={{ backgroundColor: p.photoUrl ? undefined : (primaryColor?.hex ?? "#e7ded4") }}
          >
            {/* eslint-disable-next-line @next/next/no-img-element */}
            {p.photoUrl && <img src={p.photoUrl} alt={p.name ?? "Peça"} className="h-full w-full object-cover" />}
            {!p.available && (
              <span className="absolute left-3 top-3 rounded-full bg-card/90 px-3 py-1 text-xs font-medium">Usada</span>
            )}
          </div>
        </div>

        <div>
          <h2 className="title-serif text-[1.75rem]">{p.name ?? name(categories.data, p.categoryId) ?? "Peça"}</h2>
          <p className="mt-1 text-sm text-ink/55">
            {[SLOT_LABEL[p.slot], name(colors.data, p.primaryColorId)].filter(Boolean).join(" · ")}
          </p>
        </div>

        <div className="flex gap-2">
          <Button className="flex-1" onClick={toggleUse} disabled={availability.isPending}>
            {p.available ? "Marcar como usada" : "Marcar como disponível"}
          </Button>
          <Button variant="secondary" onClick={() => setEditing(true)}>
            Editar
          </Button>
        </div>

        <dl className="glass rounded-3xl bg-card px-5 py-1">
          <Row label="Posição no look" value={SLOT_LABEL[p.slot]} />
          <Row label="Categoria" value={name(categories.data, p.categoryId)} />
          <Row label="Cor principal" value={name(colors.data, p.primaryColorId)} />
          <Row label="Cor secundária" value={name(colors.data, p.secondaryColorId)} />
          <Row label="Formalidade" value={p.formality} />
          <Row label="Faixa térmica" value={p.thermalBand} />
          <Row label="Estampa" value={name(patterns.data, p.patternId)} />
          <Row label="Tecido" value={name(fabrics.data, p.fabricId)} />
          <Row label="Manga" value={name(sleeves.data, p.sleeveLengthId)} />
          <Row label="Comprimento" value={p.pieceLength} />
          <Row label="Marca" value={p.brand} />
          <Row label="Pede terceira peça" value={p.wornAlone ? undefined : "Sim"} />
          <Row label="Vezes usada" value={p.timesUsed} />
          <Row label="Último uso" value={p.lastUse ? new Date(p.lastUse + "T00:00").toLocaleDateString("pt-BR") : undefined} />
        </dl>

        {p.tagIds.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {p.tagIds.map((eid) => (
              <Chip key={eid} active>
                {tags.data?.find((e) => e.id === eid)?.name ?? "…"}
              </Chip>
            ))}
          </div>
        )}

        <VerdictSection pieceId={p.id} />

        {error && <ErrorBanner message={error} />}

        {confirming ? (
          <div className="flex flex-col gap-3 rounded-3xl bg-red-50 dark:bg-red-950/50 p-4">
            <p className="text-sm">{inLooks ?? "Excluir esta peça? Não dá para desfazer."}</p>
            <div className="flex gap-2">
              <Button
                variant="secondary"
                className="flex-1"
                onClick={() => {
                  setConfirming(false);
                  setInLooks(null);
                }}
              >
                Manter
              </Button>
              <Button variant="danger" className="flex-1" onClick={() => destroy(inLooks !== null)} disabled={remove.isPending}>
                {inLooks ? "Excluir mesmo assim" : "Excluir"}
              </Button>
            </div>
          </div>
        ) : (
          <Button variant="danger" onClick={() => setConfirming(true)}>
            Excluir peça
          </Button>
        )}
      </div>
    </>
  );
}
