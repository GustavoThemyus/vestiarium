"use client";

import { useCatalog } from "@/lib/queries";
import type { PieceSummary, Slot } from "@/lib/types";
import { useT } from "@/lib/i18n";

/** Frame of a piece: the photo, or a block in the piece's color while there is no photo. */
export function Thumbnail({
  piece,
  className = "",
  label = false,
}: {
  piece: PieceSummary;
  className?: string;
  label?: boolean;
}) {
  const t = useT();
  const colors = useCatalog("colors", true);
  const categories = useCatalog("categories", true);
  const color = colors.data?.find((c) => c.id === piece.primaryColorId)?.hex ?? "#e7ded4";
  const name = piece.name ?? t(categories.data?.find((c) => c.id === piece.categoryId)?.name ?? "Peça");
  return (
    <div
      className={`relative overflow-hidden rounded-2xl ring-1 ring-inset ring-black/10 ${className}`}
      style={{ backgroundColor: piece.photoUrl ? "#fff" : color }}
      title={name}
    >
      {/* eslint-disable-next-line @next/next/no-img-element */}
      {piece.photoUrl && <img src={piece.photoUrl} alt={name} className="absolute inset-0 h-full w-full bg-white object-contain" />}
      {label && (
        <span className="absolute inset-x-1.5 bottom-1.5 truncate rounded-full bg-card/90 px-2 py-0.5 text-center text-[11px]">
          {name}
        </span>
      )}
    </div>
  );
}

const MAIN_GROUP: Slot[] = ["TOPO", "PECA_UNICA", "BASE", "CALCADO"];

/**
 * Vertical collage (RF-19): top, bottom and footwear stacked; third piece, bag and accessories in the column
 * beside them. Bag and accessory stay in separate blocks, as in the registration.
 */
export function Collage({ items, labels = false }: { items: PieceSummary[]; labels?: boolean }) {
  const main = items.filter((p) => MAIN_GROUP.includes(p.slot));
  const side = items.filter((p) => !MAIN_GROUP.includes(p.slot));
  const onlyOne = main.some((p) => p.slot === "PECA_UNICA");
  return (
    <div className="flex gap-2">
      <div className="flex min-w-0 flex-[2] flex-col gap-2">
        {main.map((p) => (
          <Thumbnail
            key={p.id}
            piece={p}
            label={labels}
            className={p.slot === "CALCADO" ? "aspect-[2/1]" : onlyOne ? "aspect-[3/4]" : "aspect-square"}
          />
        ))}
      </div>
      {side.length > 0 && (
        <div className="flex min-w-0 flex-1 flex-col gap-2">
          {side.map((p) => (
            <Thumbnail key={p.id} piece={p} label={labels} className="aspect-square" />
          ))}
        </div>
      )}
    </div>
  );
}
