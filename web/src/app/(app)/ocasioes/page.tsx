"use client";

import { useState } from "react";
import { IconeLixeira, IconeMais } from "@/components/icones";
import {
  Botao,
  CabecalhoTela,
  Campo,
  CLASSE_CARTAO,
  CLASSE_INPUT,
  Carregando,
  ConfirmarExclusao,
  Chip,
  Erro,
  Interruptor,
  Sheet,
  mensagemDeErro,
} from "@/components/ui";
import { useAtivarOcasiao, useCatalogo, useExcluirOcasiao, useOcasioes, useSalvarOcasiao } from "@/lib/queries";
import { AMBIENTE_ROTULO, type AmbienteTermico, type Ocasiao } from "@/lib/types";

function FormOcasiao({ ocasiao, aoFechar }: { ocasiao?: Ocasiao; aoFechar: () => void }) {
  const categorias = useCatalogo("categorias", true);
  const salvar = useSalvarOcasiao();
  const [nome, setNome] = useState(ocasiao?.nome ?? "");
  const [formalidade, setFormalidade] = useState(ocasiao?.formalidadeMinima ?? 2);
  const [ambiente, setAmbiente] = useState<AmbienteTermico>(ocasiao?.ambienteTermico ?? "NEUTRO");
  const [fechado, setFechado] = useState(ocasiao?.exigeCalcadoFechado ?? false);
  const [proibidas, setProibidas] = useState<number[]>(ocasiao?.categoriasProibidasIds ?? []);
  const [erro, setErro] = useState<string | null>(null);

  async function enviar(e: React.FormEvent) {
    e.preventDefault();
    setErro(null);
    if (!nome.trim()) return setErro("Informe o nome");
    try {
      await salvar.mutateAsync({
        id: ocasiao?.id,
        corpo: {
          nome: nome.trim(),
          formalidadeMinima: formalidade,
          exigeCalcadoFechado: fechado,
          ambienteTermico: ambiente,
          categoriasProibidasIds: proibidas,
        },
      });
      aoFechar();
    } catch (e2) {
      setErro(mensagemDeErro(e2));
    }
  }

  return (
    <form onSubmit={enviar} className="flex flex-col gap-4" noValidate>
      <Campo rotulo="Nome">
        <input value={nome} onChange={(e) => setNome(e.target.value)} maxLength={80} className={CLASSE_INPUT} autoFocus />
      </Campo>
      <div className="flex flex-col gap-2">
        <h3 className="text-sm font-medium text-tinta/80">Formalidade mínima (1 pijama, 5 cerimônia)</h3>
        <div className="flex gap-2">
          {[1, 2, 3, 4, 5].map((n) => (
            <button
              key={n}
              type="button"
              onClick={() => setFormalidade(n)}
              className={`h-12 flex-1 rounded-full border-2 ${
                formalidade === n ? "border-vinho bg-vinho text-sobre-vinho" : "border-borda bg-cartao"
              }`}
            >
              {n}
            </button>
          ))}
        </div>
      </div>
      <div className="flex flex-col gap-2">
        <h3 className="text-sm font-medium text-tinta/80">Como é o ambiente?</h3>
        <div className="flex gap-2">
          {(Object.keys(AMBIENTE_ROTULO) as AmbienteTermico[]).map((a) => (
            <button
              key={a}
              type="button"
              onClick={() => setAmbiente(a)}
              className={`h-12 flex-1 rounded-full border-2 ${
                ambiente === a ? "border-vinho bg-vinho text-sobre-vinho" : "border-borda bg-cartao"
              }`}
            >
              {AMBIENTE_ROTULO[a]}
            </button>
          ))}
        </div>
        <p className="text-xs text-tinta/55">
          Frio pede peças quentes na soma com a terceira peça; quente pede uma base leve. Com duas ocasiões opostas, o
          app só sugere look com terceira peça.
        </p>
      </div>
      <label className="flex h-12 items-center gap-3">
        <input type="checkbox" checked={fechado} onChange={(e) => setFechado(e.target.checked)} className="h-6 w-6 accent-vinho" />
        <span className="text-base">Exige calçado fechado</span>
      </label>
      <div className="flex flex-col gap-2">
        <h3 className="text-sm font-medium text-tinta/80">Categorias proibidas</h3>
        <div className="flex flex-wrap gap-2">
          {categorias.data
            ?.filter((c) => c.ativo || proibidas.includes(c.id))
            .map((c) => (
              <Chip
                key={c.id}
                ativo={proibidas.includes(c.id)}
                onClick={() =>
                  setProibidas((atual) => (atual.includes(c.id) ? atual.filter((x) => x !== c.id) : [...atual, c.id]))
                }
              >
                {c.nome}
              </Chip>
            ))}
        </div>
      </div>
      {erro && <Erro mensagem={erro} />}
      <Botao type="submit" disabled={salvar.isPending}>
        {salvar.isPending ? "Salvando…" : "Salvar"}
      </Botao>
    </form>
  );
}

export default function Ocasioes() {
  const lista = useOcasioes(true);
  const categorias = useCatalogo("categorias", true);
  const ativar = useAtivarOcasiao();
  const excluir = useExcluirOcasiao();
  const [apagando, setApagando] = useState<Ocasiao | null>(null);
  const [editando, setEditando] = useState<Ocasiao | "nova" | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  async function alternarAtivo(o: Ocasiao) {
    setErro(null);
    try {
      await ativar.mutateAsync({ id: o.id, ativo: !o.ativo });
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  return (
    <>
      <CabecalhoTela
        titulo="Ocasiões"
        voltar="/mais"
        acao={
          <button
            type="button"
            aria-label="Nova ocasião"
            onClick={() => setEditando("nova")}
            className="flex h-11 w-11 items-center justify-center rounded-full bg-vinho text-sobre-vinho"
          >
            <IconeMais width={22} height={22} />
          </button>
        }
      />
      <div className="flex flex-col gap-4 px-5 py-2">
        <p className="px-1 text-xs leading-relaxed text-tinta/55">
          O dress code de cada ocasião é seu: formalidade mínima, calçado e o que não pode. Se um look quebrar a regra, o
          app avisa e você decide.
        </p>
        {erro && <Erro mensagem={erro} />}
        {lista.isPending ? (
          <Carregando />
        ) : lista.isError ? (
          <Erro mensagem={mensagemDeErro(lista.error)} />
        ) : (
          <ul className={`${CLASSE_CARTAO} overflow-hidden`}>
            {lista.data.map((o) => (
              <li key={o.id} className="flex min-h-[4.75rem] items-center gap-3 border-b border-linha/70 pl-5 pr-2 last:border-0">
                <button
                  type="button"
                  onClick={() => setEditando(o)}
                  className={`min-w-0 flex-1 py-3 text-left ${o.ativo ? "" : "opacity-45"}`}
                >
                  <span className="block truncate text-base">{o.nome}</span>
                  <span className="block text-xs text-tinta/55">
                    {[
                      `formalidade ≥ ${o.formalidadeMinima}`,
                      o.exigeCalcadoFechado && "calçado fechado",
                      o.ambienteTermico !== "NEUTRO" && `ambiente ${AMBIENTE_ROTULO[o.ambienteTermico].toLowerCase()}`,
                      o.categoriasProibidasIds.length > 0 &&
                        `sem ${o.categoriasProibidasIds
                          .map((id) => categorias.data?.find((c) => c.id === id)?.nome?.toLowerCase())
                          .filter(Boolean)
                          .join(", ")}`,
                      !o.ativo && "desligada",
                    ]
                      .filter(Boolean)
                      .join(" · ")}
                  </span>
                </button>
                <Interruptor ligado={o.ativo} rotulo={`${o.nome} ativa`} onChange={() => alternarAtivo(o)} />
                <button
                  type="button"
                  aria-label={`Apagar ${o.nome}`}
                  onClick={() => setApagando(o)}
                  className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-tinta/50 active:bg-linha/50"
                >
                  <IconeLixeira width={20} height={20} />
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>
      <ConfirmarExclusao
        alvo={apagando?.nome ?? null}
        texto="será apagada de vez. Isso não pode ser desfeito."
        onFechar={() => setApagando(null)}
        onConfirmar={async () => {
          if (apagando) await excluir.mutateAsync(apagando.id);
        }}
      />
      <Sheet
        aberto={editando !== null}
        onFechar={() => setEditando(null)}
        titulo={editando === "nova" ? "Nova ocasião" : "Editar ocasião"}
      >
        {editando !== null && (
          <FormOcasiao
            key={editando === "nova" ? "nova" : editando.id}
            ocasiao={editando === "nova" ? undefined : editando}
            aoFechar={() => setEditando(null)}
          />
        )}
      </Sheet>
    </>
  );
}
