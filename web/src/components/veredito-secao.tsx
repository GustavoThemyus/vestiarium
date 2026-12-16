"use client";

import { useState } from "react";
import { Miniatura } from "@/components/colagem";
import { IconeFechar } from "@/components/icones";
import { Botao, CLASSE_CARTAO, Carregando, Erro, Sheet, mensagemDeErro } from "@/components/ui";
import { usePecas, useRegistrarVeredito, useRemoverVeredito, useVereditos } from "@/lib/queries";
import type { Peca, PecaResumo, Veredito } from "@/lib/types";

const ROTULO: Record<Veredito, string> = { COMBINA: "Combina", NAO_COMBINA: "Não combina" };

function paraResumo(p: Peca): PecaResumo {
  return {
    id: p.id,
    nome: p.nome,
    slot: p.slot,
    categoriaId: p.categoriaId,
    corPrimariaId: p.corPrimariaId,
    fotoUrl: p.fotoUrl,
    disponivel: p.disponivel,
  };
}

/** RF-21: o que ela decide sobre um par de pecas. Peca contra peca vale mais que a regra de cor (RN-21). */
export function VereditoSecao({ pecaId }: { pecaId: number }) {
  const vereditos = useVereditos(pecaId);
  const registrar = useRegistrarVeredito();
  const remover = useRemoverVeredito();
  const [aberto, setAberto] = useState(false);
  const [outra, setOutra] = useState<Peca | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const pecas = usePecas({});

  const todas = (pecas.data?.pages.flatMap((p) => p.itens) ?? []).filter((p) => p.id !== pecaId);
  const jaRegistradas = new Set(
    vereditos.data?.map((v) => (v.pecaA.id === pecaId ? v.pecaB.id : v.pecaA.id)) ?? [],
  );

  function fechar() {
    setAberto(false);
    setOutra(null);
    setErro(null);
  }

  async function escolher(veredito: Veredito) {
    if (!outra) return;
    setErro(null);
    try {
      await registrar.mutateAsync({ pecaAId: pecaId, pecaBId: outra.id, veredito });
      fechar();
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  return (
    <section aria-label="Combinações" className={`${CLASSE_CARTAO} p-5`}>
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="text-base font-medium">Combina com…</h2>
        <Botao tamanho="pequeno" variante="secundario" onClick={() => setAberto(true)}>
          Registrar
        </Botao>
      </div>
      {vereditos.isPending ? (
        <p className="text-sm text-tinta/55">Carregando…</p>
      ) : vereditos.isError ? (
        <Erro mensagem={mensagemDeErro(vereditos.error)} />
      ) : vereditos.data.length === 0 ? (
        <p className="text-sm text-tinta/55">
          Nenhum par registrado. Diga o que combina ou não com esta peça e as sugestões passam a respeitar.
        </p>
      ) : (
        <ul className="flex flex-col gap-2">
          {vereditos.data.map((v) => {
            const par = v.pecaA.id === pecaId ? v.pecaB : v.pecaA;
            return (
              <li key={v.id} className="flex items-center gap-3">
                <Miniatura peca={par} className="h-12 w-12 shrink-0" />
                <span className="min-w-0 flex-1 truncate text-sm">{par.nome ?? "Peça"}</span>
                <span
                  className={`shrink-0 rounded-full px-3 py-1 text-xs font-medium ${
                    v.veredito === "COMBINA" ? "bg-green-50 dark:bg-green-950/50 text-green-800 dark:text-green-200" : "bg-red-50 dark:bg-red-950/50 text-red-700 dark:text-red-300"
                  }`}
                >
                  {ROTULO[v.veredito]}
                </span>
                <button
                  type="button"
                  aria-label="Apagar veredito"
                  disabled={remover.isPending}
                  onClick={() => remover.mutate(v.id)}
                  className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-creme"
                >
                  <IconeFechar width={16} height={16} />
                </button>
              </li>
            );
          })}
        </ul>
      )}

      <Sheet aberto={aberto} onFechar={fechar} titulo={outra ? "Combina ou não?" : "Escolher a outra peça"}>
        {outra ? (
          <div className="flex flex-col gap-4">
            <div className="mx-auto w-32">
              <Miniatura peca={paraResumo(outra)} className="aspect-[4/5]" />
            </div>
            {erro && <Erro mensagem={erro} />}
            <div className="flex gap-2">
              <Botao className="flex-1" disabled={registrar.isPending} onClick={() => escolher("COMBINA")}>
                Combina
              </Botao>
              <Botao variante="secundario" className="flex-1" disabled={registrar.isPending} onClick={() => escolher("NAO_COMBINA")}>
                Não combina
              </Botao>
            </div>
            <Botao variante="fantasma" onClick={() => setOutra(null)}>
              Escolher outra peça
            </Botao>
          </div>
        ) : pecas.isPending ? (
          <Carregando />
        ) : todas.length === 0 ? (
          <p className="py-6 text-center text-sm text-tinta/55">Cadastre mais peças para registrar combinações.</p>
        ) : (
          <>
            <ul className="grid grid-cols-3 gap-2.5">
              {todas.map((p) => (
                <li key={p.id}>
                  <button type="button" onClick={() => setOutra(p)} className="relative block w-full" aria-label={p.nome ?? "Peça"}>
                    <Miniatura peca={paraResumo(p)} className="aspect-[4/5]" rotulo />
                    {jaRegistradas.has(p.id) && (
                      <span className="absolute left-1.5 top-1.5 rounded-full bg-cartao/90 px-2 py-0.5 text-[10px] font-medium">
                        Registrado
                      </span>
                    )}
                  </button>
                </li>
              ))}
            </ul>
            {pecas.hasNextPage && (
              <Botao variante="secundario" className="mt-4 w-full" disabled={pecas.isFetchingNextPage} onClick={() => pecas.fetchNextPage()}>
                Mostrar mais
              </Botao>
            )}
          </>
        )}
      </Sheet>
    </section>
  );
}
