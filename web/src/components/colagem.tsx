"use client";

import { useCatalogo } from "@/lib/queries";
import type { PecaResumo, Slot } from "@/lib/types";

/** Quadro de uma peca: foto, ou um bloco da cor da peca quando ainda nao ha foto. */
export function Miniatura({
  peca,
  className = "",
  rotulo = false,
}: {
  peca: PecaResumo;
  className?: string;
  rotulo?: boolean;
}) {
  const cores = useCatalogo("cores", true);
  const categorias = useCatalogo("categorias", true);
  const cor = cores.data?.find((c) => c.id === peca.corPrimariaId)?.hex ?? "#e7ded4";
  const nome = peca.nome ?? categorias.data?.find((c) => c.id === peca.categoriaId)?.nome ?? "Peça";
  return (
    <div
      className={`relative overflow-hidden rounded-2xl ring-1 ring-inset ring-black/10 ${className}`}
      style={{ backgroundColor: peca.fotoUrl ? "#fff" : cor }}
      title={nome}
    >
      {/* eslint-disable-next-line @next/next/no-img-element */}
      {peca.fotoUrl && <img src={peca.fotoUrl} alt={nome} className="absolute inset-0 h-full w-full object-cover" />}
      {rotulo && (
        <span className="absolute inset-x-1.5 bottom-1.5 truncate rounded-full bg-cartao/90 px-2 py-0.5 text-center text-[11px]">
          {nome}
        </span>
      )}
    </div>
  );
}

const PRINCIPAL: Slot[] = ["TOPO", "PECA_UNICA", "BASE", "CALCADO"];

/**
 * Colagem vertical (RF-19): topo, base e calcado empilhados; terceira peca, bolsa e acessorios na coluna
 * ao lado. Bolsa e acessorio ficam em blocos separados, como no cadastro.
 */
export function Colagem({ itens, rotulos = false }: { itens: PecaResumo[]; rotulos?: boolean }) {
  const principal = itens.filter((p) => PRINCIPAL.includes(p.slot));
  const lateral = itens.filter((p) => !PRINCIPAL.includes(p.slot));
  const unica = principal.some((p) => p.slot === "PECA_UNICA");
  return (
    <div className="flex gap-2">
      <div className="flex min-w-0 flex-[2] flex-col gap-2">
        {principal.map((p) => (
          <Miniatura
            key={p.id}
            peca={p}
            rotulo={rotulos}
            className={p.slot === "CALCADO" ? "aspect-[2/1]" : unica ? "aspect-[3/4]" : "aspect-square"}
          />
        ))}
      </div>
      {lateral.length > 0 && (
        <div className="flex min-w-0 flex-1 flex-col gap-2">
          {lateral.map((p) => (
            <Miniatura key={p.id} peca={p} rotulo={rotulos} className="aspect-square" />
          ))}
        </div>
      )}
    </div>
  );
}
