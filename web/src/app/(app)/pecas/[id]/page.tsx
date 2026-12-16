"use client";

import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { PecaForm } from "@/components/peca-form";
import { VereditoSecao } from "@/components/veredito-secao";
import { ApiError } from "@/lib/api";
import { Botao, CabecalhoTela, Carregando, Chip, Erro, mensagemDeErro } from "@/components/ui";
import { useCatalogo, useDisponibilidade, useEtiquetas, useExcluirPeca, usePeca } from "@/lib/queries";
import { SLOT_ROTULO } from "@/lib/types";

function Linha({ rotulo, valor }: { rotulo: string; valor?: string | number | null }) {
  if (valor === null || valor === undefined || valor === "") return null;
  return (
    <div className="flex justify-between gap-4 border-b border-linha/70 py-3.5 text-sm last:border-0">
      <dt className="text-tinta/55">{rotulo}</dt>
      <dd className="text-right font-medium">{valor}</dd>
    </div>
  );
}

export default function DetalhePeca() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const pecaId = Number(id);
  const peca = usePeca(pecaId);
  const categorias = useCatalogo("categorias", true);
  const cores = useCatalogo("cores", true);
  const estampas = useCatalogo("estampas", true);
  const tecidos = useCatalogo("tecidos", true);
  const mangas = useCatalogo("comprimentos-manga", true);
  const etiquetas = useEtiquetas();
  const disponibilidade = useDisponibilidade();
  const excluir = useExcluirPeca();
  const [editando, setEditando] = useState(false);
  const [confirmando, setConfirmando] = useState(false);
  const [emLooks, setEmLooks] = useState<string | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  if (peca.isPending) return <Carregando tipo="tela" />;
  if (peca.isError || !peca.data) {
    return (
      <>
        <CabecalhoTela titulo="Peça" voltar="/pecas" />
        <div className="p-5">
          <Erro mensagem={mensagemDeErro(peca.error)} />
        </div>
      </>
    );
  }

  const p = peca.data;
  const nome = (lista: { id: number; nome: string }[] | undefined, alvo: number | null) =>
    alvo ? lista?.find((x) => x.id === alvo)?.nome : undefined;
  const corPrimaria = cores.data?.find((c) => c.id === p.corPrimariaId);

  if (editando) {
    return (
      <>
        <CabecalhoTela titulo="Editar peça" voltar={`/pecas/${p.id}`} />
        <PecaForm peca={p} />
      </>
    );
  }

  async function alternarUso() {
    setErro(null);
    try {
      await disponibilidade.mutateAsync({ id: p.id, disponivel: !p.disponivel });
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  /** RF-08 / RN-26: se a peca esta em looks, o servidor pede confirmacao e deixa esses looks incompletos. */
  async function apagar(confirmar = false) {
    setErro(null);
    try {
      await excluir.mutateAsync({ id: p.id, confirmar });
      router.replace("/pecas");
    } catch (e) {
      if (e instanceof ApiError && e.codigo === "PECA_EM_LOOKS") setEmLooks(e.message);
      else setErro(mensagemDeErro(e));
    }
  }

  return (
    <>
      <CabecalhoTela titulo={nome(categorias.data, p.categoriaId) ?? "Peça"} voltar="/pecas" />
      <div className="flex flex-col gap-5 px-5 py-2">
        <div className="vidro rounded-3xl bg-cartao p-2">
          <div
            className="relative flex aspect-[4/5] w-full items-center justify-center overflow-hidden rounded-[1.25rem] ring-1 ring-inset ring-black/10"
            style={{ backgroundColor: p.fotoUrl ? undefined : (corPrimaria?.hex ?? "#e7ded4") }}
          >
            {/* eslint-disable-next-line @next/next/no-img-element */}
            {p.fotoUrl && <img src={p.fotoUrl} alt={p.nome ?? "Peça"} className="h-full w-full object-cover" />}
            {!p.disponivel && (
              <span className="absolute left-3 top-3 rounded-full bg-cartao/90 px-3 py-1 text-xs font-medium">Usada</span>
            )}
          </div>
        </div>

        <div>
          <h2 className="titulo-serif text-[1.75rem]">{p.nome ?? nome(categorias.data, p.categoriaId) ?? "Peça"}</h2>
          <p className="mt-1 text-sm text-tinta/55">
            {[SLOT_ROTULO[p.slot], nome(cores.data, p.corPrimariaId)].filter(Boolean).join(" · ")}
          </p>
        </div>

        <div className="flex gap-2">
          <Botao className="flex-1" onClick={alternarUso} disabled={disponibilidade.isPending}>
            {p.disponivel ? "Marcar como usada" : "Marcar como disponível"}
          </Botao>
          <Botao variante="secundario" onClick={() => setEditando(true)}>
            Editar
          </Botao>
        </div>

        <dl className="vidro rounded-3xl bg-cartao px-5 py-1">
          <Linha rotulo="Posição no look" valor={SLOT_ROTULO[p.slot]} />
          <Linha rotulo="Categoria" valor={nome(categorias.data, p.categoriaId)} />
          <Linha rotulo="Cor principal" valor={nome(cores.data, p.corPrimariaId)} />
          <Linha rotulo="Cor secundária" valor={nome(cores.data, p.corSecundariaId)} />
          <Linha rotulo="Formalidade" valor={p.formalidade} />
          <Linha rotulo="Faixa térmica" valor={p.faixaTermica} />
          <Linha rotulo="Estampa" valor={nome(estampas.data, p.estampaId)} />
          <Linha rotulo="Tecido" valor={nome(tecidos.data, p.tecidoId)} />
          <Linha rotulo="Manga" valor={nome(mangas.data, p.comprimentoMangaId)} />
          <Linha rotulo="Comprimento" valor={p.comprimentoPeca} />
          <Linha rotulo="Marca" valor={p.marca} />
          <Linha rotulo="Pede terceira peça" valor={p.vesteSozinha ? undefined : "Sim"} />
          <Linha rotulo="Vezes usada" valor={p.vezesUsada} />
          <Linha rotulo="Último uso" valor={p.ultimoUso ? new Date(p.ultimoUso + "T00:00").toLocaleDateString("pt-BR") : undefined} />
        </dl>

        {p.etiquetaIds.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {p.etiquetaIds.map((eid) => (
              <Chip key={eid} ativo>
                {etiquetas.data?.find((e) => e.id === eid)?.nome ?? "…"}
              </Chip>
            ))}
          </div>
        )}

        <VereditoSecao pecaId={p.id} />

        {erro && <Erro mensagem={erro} />}

        {confirmando ? (
          <div className="flex flex-col gap-3 rounded-3xl bg-red-50 dark:bg-red-950/50 p-4">
            <p className="text-sm">{emLooks ?? "Excluir esta peça? Não dá para desfazer."}</p>
            <div className="flex gap-2">
              <Botao
                variante="secundario"
                className="flex-1"
                onClick={() => {
                  setConfirmando(false);
                  setEmLooks(null);
                }}
              >
                Manter
              </Botao>
              <Botao variante="perigo" className="flex-1" onClick={() => apagar(emLooks !== null)} disabled={excluir.isPending}>
                {emLooks ? "Excluir mesmo assim" : "Excluir"}
              </Botao>
            </div>
          </div>
        ) : (
          <Botao variante="perigo" onClick={() => setConfirmando(true)}>
            Excluir peça
          </Botao>
        )}
      </div>
    </>
  );
}
