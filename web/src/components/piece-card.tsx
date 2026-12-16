import Link from "next/link";
import type { CatalogItem, Piece } from "@/lib/types";
import { useT } from "@/lib/i18n";

/**
 * Piece in the grid: white card with a glass border, rounded photo. An unavailable one is faded with a "Usada"
 * badge (RN-05).
 */
export function PieceCard({ piece, categories, colors }: { piece: Piece; categories: CatalogItem[]; colors: CatalogItem[] }) {
  const t = useT();
  const found = categories.find((c) => c.id === piece.categoryId)?.name;
  const category = found && t(found);
  const color = colors.find((c) => c.id === piece.primaryColorId);
  const title = piece.name ?? category ?? t("Peça");

  return (
    <Link
      href={`/pieces/${piece.id}`}
      className={`glass block rounded-3xl bg-card p-2 transition-opacity active:opacity-80 ${piece.available ? "" : "opacity-60"}`}
    >
      <div
        className="relative aspect-[4/5] overflow-hidden rounded-[1.25rem] ring-1 ring-inset ring-black/10"
        style={{ backgroundColor: piece.photoUrl ? undefined : (color?.hex ?? "#e7ded4") }}
      >
        {/* eslint-disable-next-line @next/next/no-img-element */}
        {piece.photoUrl && <img src={piece.photoUrl} alt={title} className="absolute inset-0 h-full w-full object-cover" />}
        {!piece.available && (
          <span className="absolute left-2 top-2 rounded-full bg-card/90 px-2.5 py-1 text-[11px] font-medium text-ink">
            {t("Usada")}
          </span>
        )}
      </div>
      <div className="px-2 pb-1.5 pt-2.5">
        <p className="truncate text-sm font-medium">{title}</p>
        <p className="truncate text-xs text-ink/55">{[category, color && t(color.name)].filter(Boolean).join(" · ")}</p>
      </div>
    </Link>
  );
}
