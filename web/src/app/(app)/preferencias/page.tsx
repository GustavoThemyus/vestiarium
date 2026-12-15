"use client";

import { useState } from "react";
import { Botao, CabecalhoTela, CLASSE_CARTAO, CLASSE_INPUT, Campo, Carregando, Erro, mensagemDeErro } from "@/components/ui";
import { IconeLixeira } from "@/components/icones";
import { useCatalogo, useMarcarPreferencia, usePreferencias, useRemoverPreferencia } from "@/lib/queries";
import type { ItemCatalogo, PreferenciaCor, Veredito } from "@/lib/types";

/** Quantas confirmações o app espera antes de tratar um par como gosto seu (espelha o backend). */
const CONFIRMACOES = 3;

function Bolinha({ cor }: { cor?: ItemCatalogo }) {
  return (
    <span
      aria-hidden
      className="inline-block h-6 w-6 shrink-0 rounded-full border border-black/10"
      style={{ backgroundColor: cor?.hex ?? "#e5e5e5" }}
    />
  );
}

function Par({ a, b }: { a?: ItemCatalogo; b?: ItemCatalogo }) {
  return (
    <div className="flex min-w-0 items-center gap-3">
      <span className="flex shrink-0 -space-x-2">
        <Bolinha cor={a} />
        <Bolinha cor={b} />
      </span>
      <span className="min-w-0 truncate text-base">
        {a?.nome ?? "Cor removida"} e {b?.nome ?? "cor removida"}
      </span>
    </div>
  );
}

function LinhaDePreferencia({
  p,
  cores,
  aoApagar,
  apagando,
}: {
  p: PreferenciaCor;
  cores: Map<number, ItemCatalogo>;
  aoApagar: () => void;
  apagando: boolean;
}) {
  const aprendida = p.origem === "APRENDIDA";
  return (
    <li className="flex items-center gap-3 py-3">
      <div className="min-w-0 flex-1">
        <Par a={cores.get(p.corAId)} b={cores.get(p.corBId)} />
        <p className="mt-1 pl-[3.75rem] text-xs text-tinta/55">
          {aprendida ? `O app aprendeu: você usou junto ${p.peso} vezes` : "Você marcou"}
        </p>
      </div>
      <button
        type="button"
        onClick={aoApagar}
        disabled={apagando}
        aria-label={`Apagar a preferência ${cores.get(p.corAId)?.nome ?? ""} e ${cores.get(p.corBId)?.nome ?? ""}`}
        className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-tinta/60 active:bg-linha/50 disabled:opacity-50"
      >
        <IconeLixeira width={20} height={20} />
      </button>
    </li>
  );
}

export default function Preferencias() {
  const preferencias = usePreferencias();
  const cores = useCatalogo("cores");
  const marcar = useMarcarPreferencia();
  const remover = useRemoverPreferencia();

  const [corA, setCorA] = useState("");
  const [corB, setCorB] = useState("");
  const [erro, setErro] = useState<string | null>(null);

  const porId = new Map((cores.data ?? []).map((c) => [c.id, c]));

  async function salvar(veredito: Veredito) {
    setErro(null);
    try {
      await marcar.mutateAsync({ corAId: Number(corA), corBId: Number(corB), veredito });
      setCorA("");
      setCorB("");
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  async function apagar(id: number) {
    setErro(null);
    try {
      await remover.mutateAsync(id);
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  const lista = preferencias.data?.preferencias ?? [];
  const combinam = lista.filter((p) => p.veredito === "COMBINA");
  const naoCombinam = lista.filter((p) => p.veredito === "NAO_COMBINA");
  const observacao = preferencias.data?.emObservacao ?? [];
  const podeSalvar = corA !== "" && corB !== "" && corA !== corB && !marcar.isPending;

  return (
    <>
      <CabecalhoTela titulo="Seu gosto de cores" voltar="/mais" />
      <div className="flex flex-col gap-3 px-5 pb-8 pt-1">
        <p className={`${CLASSE_CARTAO} p-5 text-sm leading-relaxed text-tinta/75`}>
          O app não usa inteligência artificial: ele conta. Cada look que você usa soma 1 às combinações de cor dele, e com {CONFIRMACOES}{" "}
          usos a combinação vira gosto seu. Recusar uma sugestão tira 1. O que você marca aqui vale sempre e nunca é trocado sozinho.
        </p>

        <section aria-label="Marcar uma combinação" className={`${CLASSE_CARTAO} flex flex-col gap-4 p-5`}>
          <h2 className="text-base font-medium">Marcar uma combinação</h2>
          <Campo rotulo="Primeira cor">
            <select className={CLASSE_INPUT} value={corA} onChange={(e) => setCorA(e.target.value)}>
              <option value="">Escolha…</option>
              {cores.data?.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nome}
                </option>
              ))}
            </select>
          </Campo>
          <Campo rotulo="Segunda cor">
            <select className={CLASSE_INPUT} value={corB} onChange={(e) => setCorB(e.target.value)}>
              <option value="">Escolha…</option>
              {cores.data
                ?.filter((c) => String(c.id) !== corA)
                .map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.nome}
                  </option>
                ))}
            </select>
          </Campo>
          <div className="flex gap-2">
            <Botao className="flex-1" disabled={!podeSalvar} onClick={() => salvar("COMBINA")}>
              Combina
            </Botao>
            <Botao className="flex-1" variante="secundario" disabled={!podeSalvar} onClick={() => salvar("NAO_COMBINA")}>
              Não combina
            </Botao>
          </div>
          <p className="text-xs leading-relaxed text-tinta/55">
            “Não combina” tira o look da sugestão. Se a dupla já existir, a nova escolha troca a antiga.
          </p>
        </section>

        {erro && <Erro mensagem={erro} />}

        {preferencias.isPending ? (
          <Carregando />
        ) : preferencias.isError ? (
          <Erro mensagem={mensagemDeErro(preferencias.error)} />
        ) : (
          <>
            <section aria-label="Combinam" className={`${CLASSE_CARTAO} px-5 py-3`}>
              <h2 className="pt-2 text-base font-medium">Combinam ({combinam.length})</h2>
              {combinam.length === 0 ? (
                <p className="py-3 text-sm text-tinta/55">Nada ainda. Use looks ou marque acima.</p>
              ) : (
                <ul className="divide-y divide-linha">
                  {combinam.map((p) => (
                    <LinhaDePreferencia key={p.id} p={p} cores={porId} aoApagar={() => apagar(p.id)} apagando={remover.isPending} />
                  ))}
                </ul>
              )}
            </section>

            <section aria-label="Não combinam" className={`${CLASSE_CARTAO} px-5 py-3`}>
              <h2 className="pt-2 text-base font-medium">Não combinam ({naoCombinam.length})</h2>
              {naoCombinam.length === 0 ? (
                <p className="py-3 text-sm text-tinta/55">Nenhuma.</p>
              ) : (
                <ul className="divide-y divide-linha">
                  {naoCombinam.map((p) => (
                    <LinhaDePreferencia key={p.id} p={p} cores={porId} aoApagar={() => apagar(p.id)} apagando={remover.isPending} />
                  ))}
                </ul>
              )}
            </section>

            <section aria-label="Em observação" className={`${CLASSE_CARTAO} px-5 py-3`}>
              <h2 className="pt-2 text-base font-medium">Em observação ({observacao.length})</h2>
              <p className="pb-1 pt-1 text-xs leading-relaxed text-tinta/55">
                Combinações que o app está contando, mas que ainda não viraram gosto seu.
              </p>
              {observacao.length === 0 ? (
                <p className="py-3 text-sm text-tinta/55">Nada por enquanto.</p>
              ) : (
                <ul className="divide-y divide-linha">
                  {observacao.map((o) => (
                    <li key={`${o.corAId}-${o.corBId}`} className="py-3">
                      <Par a={porId.get(o.corAId)} b={porId.get(o.corBId)} />
                      <p className="mt-1 pl-[3.75rem] text-xs text-tinta/55">
                        {o.peso > 0
                          ? `Usada junto ${o.peso} de ${CONFIRMACOES} vezes`
                          : o.peso === -1
                            ? "Recusada 1 vez"
                            : `Recusada ${-o.peso} vezes: perde 1 ponto nas sugestões`}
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
