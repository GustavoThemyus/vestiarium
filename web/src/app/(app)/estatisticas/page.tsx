"use client";

import Link from "next/link";
import { useState } from "react";
import { Miniatura } from "@/components/colagem";
import { CabecalhoTela, CLASSE_CARTAO, Carregando, Chip, Erro, Vazio, mensagemDeErro } from "@/components/ui";
import { useCatalogo, useEstatisticas } from "@/lib/queries";
import { SLOT_ROTULO } from "@/lib/types";

function Numero({ valor, rotulo }: { valor: number; rotulo: string }) {
  return (
    <div className={`${CLASSE_CARTAO} flex-1 px-4 py-4 text-center`}>
      <p className="titulo-serif text-3xl">{valor}</p>
      <p className="mt-1 text-xs text-tinta/55">{rotulo}</p>
    </div>
  );
}

export default function Estatisticas() {
  const stats = useEstatisticas();
  const categorias = useCatalogo("categorias", true);
  const [soNunca, setSoNunca] = useState(false);

  const itens = stats.data?.itens.filter((i) => !soNunca || i.nuncaUsada) ?? [];

  return (
    <>
      <CabecalhoTela titulo="Uso das peças" voltar="/mais" />
      <div className="flex flex-col gap-4 px-5 py-2">
        {stats.isPending ? (
          <Carregando />
        ) : stats.isError ? (
          <Erro mensagem={mensagemDeErro(stats.error)} />
        ) : stats.data.totalPecas === 0 ? (
          <Vazio titulo="Sem peças ainda" texto="Cadastre peças e marque o que você usa para ver o ranking aqui." />
        ) : (
          <>
            <div className="flex gap-2">
              <Numero valor={stats.data.totalPecas} rotulo="peças" />
              <Numero valor={stats.data.totalUsos} rotulo="usos" />
              <Numero valor={stats.data.nuncaUsadas} rotulo="nunca usadas" />
            </div>
            <div className="flex gap-2">
              <Chip ativo={!soNunca} onClick={() => setSoNunca(false)}>
                Mais usadas
              </Chip>
              <Chip ativo={soNunca} onClick={() => setSoNunca(true)}>
                Nunca usadas
              </Chip>
            </div>
            <ul className={`${CLASSE_CARTAO} overflow-hidden`}>
              {itens.map((i) => (
                <li key={i.id} className="border-b border-linha/70 last:border-0">
                  <Link href={`/pecas/${i.id}`} className="flex items-center gap-3 px-4 py-3 active:bg-creme">
                    <Miniatura
                      peca={{ ...i, disponivel: true }}
                      className="h-14 w-14 shrink-0"
                    />
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-base">
                        {i.nome ?? categorias.data?.find((c) => c.id === i.categoriaId)?.nome ?? "Peça"}
                      </span>
                      <span className="block truncate text-xs text-tinta/55">
                        {SLOT_ROTULO[i.slot]}
                        {i.ultimoUso ? ` · último uso ${new Date(i.ultimoUso + "T00:00").toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })}` : " · nunca usada"}
                      </span>
                    </span>
                    <span className="titulo-serif shrink-0 text-2xl">{i.vezesUsada}</span>
                  </Link>
                </li>
              ))}
              {itens.length === 0 && <li className="px-5 py-6 text-center text-sm text-tinta/55">Nada por aqui.</li>}
            </ul>
          </>
        )}
      </div>
    </>
  );
}
