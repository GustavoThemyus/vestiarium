"use client";

import Link from "next/link";
import { Colagem } from "@/components/colagem";
import { IconeCoracao } from "@/components/icones";
import { useOcasioes } from "@/lib/queries";
import type { Look } from "@/lib/types";

/** Cartao de look na lista: colagem miniatura, nome, ocasioes e selo de incompleto. */
export function LookCard({ look }: { look: Look }) {
  const ocasioes = useOcasioes(true);
  const nomes = look.ocasiaoIds.map((id) => ocasioes.data?.find((o) => o.id === id)?.nome).filter(Boolean);
  return (
    <Link href={`/looks/${look.id}`} className="vidro block rounded-3xl bg-cartao p-2 active:opacity-80">
      <div className="rounded-[1.25rem] bg-creme p-2">
        <Colagem itens={look.itens} />
      </div>
      <div className="px-2 pb-1.5 pt-2.5">
        <p className="flex items-center gap-1.5 truncate text-sm font-medium">
          {look.favorito && <IconeCoracao cheio width={14} height={14} className="shrink-0 text-vinho" aria-label="Favorito" />}
          <span className="truncate">{look.nome ?? "Look sem nome"}</span>
        </p>
        <p className="truncate text-xs text-tinta/55">
          {look.incompleto ? "Incompleto: perdeu peças" : nomes.join(" · ") || `${look.itens.length} peças`}
        </p>
      </div>
    </Link>
  );
}
