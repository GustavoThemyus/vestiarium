import Link from "next/link";
import type { ItemCatalogo, Peca } from "@/lib/types";

/** Peca na grade: cartao branco com borda de vidro, foto arredondada. Indisponivel fica opaca com selo "Usada" (RN-05). */
export function PecaCard({ peca, categorias, cores }: { peca: Peca; categorias: ItemCatalogo[]; cores: ItemCatalogo[] }) {
  const categoria = categorias.find((c) => c.id === peca.categoriaId)?.nome;
  const cor = cores.find((c) => c.id === peca.corPrimariaId);
  const titulo = peca.nome ?? categoria ?? "Peça";

  return (
    <Link
      href={`/pecas/${peca.id}`}
      className={`vidro block rounded-3xl bg-cartao p-2 transition-opacity active:opacity-80 ${peca.disponivel ? "" : "opacity-60"}`}
    >
      <div
        className="relative aspect-[4/5] overflow-hidden rounded-[1.25rem] ring-1 ring-inset ring-black/10"
        style={{ backgroundColor: peca.fotoUrl ? undefined : (cor?.hex ?? "#e7ded4") }}
      >
        {/* eslint-disable-next-line @next/next/no-img-element */}
        {peca.fotoUrl && <img src={peca.fotoUrl} alt={titulo} className="absolute inset-0 h-full w-full object-cover" />}
        {!peca.disponivel && (
          <span className="absolute left-2 top-2 rounded-full bg-cartao/90 px-2.5 py-1 text-[11px] font-medium text-tinta">
            Usada
          </span>
        )}
      </div>
      <div className="px-2 pb-1.5 pt-2.5">
        <p className="truncate text-sm font-medium">{titulo}</p>
        <p className="truncate text-xs text-tinta/55">{[categoria, cor?.nome].filter(Boolean).join(" · ")}</p>
      </div>
    </Link>
  );
}
