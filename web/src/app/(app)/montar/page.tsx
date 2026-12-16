"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { Colagem, Miniatura } from "@/components/colagem";
import { IconeCheck } from "@/components/icones";
import { Botao, CabecalhoTela, CLASSE_CARTAO, CLASSE_INPUT, Carregando, Chip, Erro, Interruptor, Sheet, mensagemDeErro } from "@/components/ui";
import { useLook, useOcasioes, usePecasDoSlot, useSalvarLook } from "@/lib/queries";
import type { Look, Peca, PecaResumo, Slot } from "@/lib/types";

interface Escolha {
  topo?: PecaResumo;
  base?: PecaResumo;
  unica?: PecaResumo;
  terceira?: PecaResumo;
  calcado?: PecaResumo;
  bolsa?: PecaResumo;
  acessorios: PecaResumo[];
}

type SlotUnico = "topo" | "base" | "unica" | "terceira" | "calcado" | "bolsa";

const CHAVE: Record<Exclude<Slot, "ACESSORIO">, SlotUnico> = {
  TOPO: "topo",
  BASE: "base",
  PECA_UNICA: "unica",
  TERCEIRA_PECA: "terceira",
  CALCADO: "calcado",
  BOLSA: "bolsa",
};

const MAX_ACESSORIOS = 3; // RN-03

function resumo(p: Peca | PecaResumo): PecaResumo {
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

function deLook(look?: Look): Escolha {
  const e: Escolha = { acessorios: [] };
  for (const p of look?.itens ?? []) {
    if (p.slot === "ACESSORIO") e.acessorios.push(p);
    else e[CHAVE[p.slot]] = p;
  }
  return e;
}

/** Ordem da colagem: topo/peca unica, base, calcado, depois terceira peca, bolsa e acessorios. */
function emOrdem(e: Escolha): PecaResumo[] {
  return [e.topo, e.unica, e.base, e.calcado, e.terceira, e.bolsa, ...e.acessorios].filter(
    (p): p is PecaResumo => !!p,
  );
}

/** So orienta a tela; quem decide se o look vale e o servidor (RN-01 a RN-04). */
function oQueFalta(e: Escolha, modoUnica: boolean): string | null {
  if (modoUnica && !e.unica) return "Escolha a peça única";
  if (!modoUnica && !e.topo) return "Escolha a parte de cima";
  if (!modoUnica && !e.base) return "Escolha a parte de baixo";
  if (!e.calcado) return "Escolha o calçado";
  return null;
}

function Carrossel({
  titulo,
  ajuda,
  slot,
  selecionadas,
  onEscolher,
}: {
  titulo: string;
  ajuda?: string;
  slot: Slot;
  selecionadas: number[];
  onEscolher: (p: Peca) => void;
}) {
  const pecas = usePecasDoSlot(slot);
  return (
    <section aria-label={titulo} className={`${CLASSE_CARTAO} py-4`}>
      <div className="mb-3 flex items-baseline justify-between gap-3 px-5">
        <h2 className="text-base font-medium">{titulo}</h2>
        {ajuda && <span className="text-xs text-tinta/55">{ajuda}</span>}
      </div>
      {pecas.isPending ? (
        <p className="px-5 text-sm text-tinta/55">Carregando…</p>
      ) : pecas.isError ? (
        <p className="px-5 text-sm text-red-700 dark:text-red-300">{mensagemDeErro(pecas.error)}</p>
      ) : pecas.data.length === 0 ? (
        <p className="px-5 text-sm text-tinta/55">
          Nenhuma peça nesta posição ainda.{" "}
          <Link href="/pecas/nova" className="text-vinho underline">
            Cadastrar
          </Link>
        </p>
      ) : (
        <ul className="rolagem-horizontal flex gap-2.5 overflow-x-auto px-5 py-2">
          {pecas.data.map((p) => {
            const ativa = selecionadas.includes(p.id);
            return (
              <li key={p.id} className="w-24 shrink-0">
                <button
                  type="button"
                  aria-pressed={ativa}
                  aria-label={`${p.nome ?? "Peça"}${p.disponivel ? "" : " (usada)"}`}
                  onClick={() => onEscolher(p)}
                  className={`relative block w-full rounded-2xl ${ativa ? "ring-2 ring-vinho ring-offset-2 ring-offset-white" : ""}`}
                >
                  <Miniatura peca={resumo(p)} className={`aspect-[4/5] ${p.disponivel ? "" : "opacity-50"}`} />
                  {ativa && (
                    <span className="absolute right-1.5 top-1.5 flex h-6 w-6 items-center justify-center rounded-full bg-vinho text-sobre-vinho">
                      <IconeCheck width={14} height={14} />
                    </span>
                  )}
                  {!p.disponivel && (
                    <span className="absolute left-1.5 top-1.5 rounded-full bg-cartao/90 px-2 py-0.5 text-[10px] font-medium">
                      Usada
                    </span>
                  )}
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}

function Montador({ inicial }: { inicial?: Look }) {
  const router = useRouter();
  const [escolha, setEscolha] = useState<Escolha>(() => deLook(inicial));
  const [modoUnica, setModoUnica] = useState(() => !!deLook(inicial).unica);
  const [salvando, setSalvando] = useState(false);
  const [nome, setNome] = useState(inicial?.nome ?? "");
  const [ocasioesEscolhidas, setOcasioesEscolhidas] = useState<number[]>(inicial?.ocasiaoIds ?? []);
  const [erro, setErro] = useState<string | null>(null);
  const ocasioes = useOcasioes();
  const salvar = useSalvarLook();

  const pecas = emOrdem(escolha);
  const falta = oQueFalta(escolha, modoUnica);

  function alternarUnico(chave: SlotUnico, p: Peca) {
    setEscolha((e) => ({ ...e, [chave]: e[chave]?.id === p.id ? undefined : resumo(p) }));
  }

  function alternarAcessorio(p: Peca) {
    setEscolha((e) => {
      if (e.acessorios.some((a) => a.id === p.id)) return { ...e, acessorios: e.acessorios.filter((a) => a.id !== p.id) };
      if (e.acessorios.length >= MAX_ACESSORIOS) return e;
      return { ...e, acessorios: [...e.acessorios, resumo(p)] };
    });
  }

  function trocarModo(unica: boolean) {
    setModoUnica(unica);
    // RN-02: peca unica bloqueia topo e base; ao trocar de modo, a escolha do outro lado sai.
    setEscolha((e) => (unica ? { ...e, topo: undefined, base: undefined } : { ...e, unica: undefined }));
  }

  async function confirmar() {
    setErro(null);
    try {
      const look = await salvar.mutateAsync({
        id: inicial?.id,
        corpo: { nome: nome.trim() || undefined, ocasiaoIds: ocasioesEscolhidas, pecaIds: pecas.map((p) => p.id) },
      });
      router.push(`/looks/${look.id}`);
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  const ids = (p?: PecaResumo) => (p ? [p.id] : []);

  return (
    <>
      <div className="flex flex-col gap-3 px-5 pb-4 pt-1">
        <input
          value={nome}
          onChange={(e) => setNome(e.target.value)}
          maxLength={120}
          aria-label="Nome do look"
          className={CLASSE_INPUT}
          placeholder="Nome do look (opcional). Ex.: Reunião de segunda"
        />
        {pecas.length > 0 && (
          <div className={`${CLASSE_CARTAO} p-4`}>
            <p className="mb-3 text-sm text-tinta/55">Prévia</p>
            <div className="mx-auto max-w-[15rem]">
              <Colagem itens={pecas} />
            </div>
          </div>
        )}

        <div className={`${CLASSE_CARTAO} flex items-center justify-between gap-3 py-2 pl-5 pr-2`}>
          <span className="min-w-0">
            <span className="block text-base">Vestido ou macacão</span>
            <span className="block text-xs text-tinta/55">Peça única ocupa topo e base</span>
          </span>
          <Interruptor ligado={modoUnica} onChange={trocarModo} rotulo="Usar peça única" />
        </div>

        {modoUnica ? (
          <Carrossel titulo="Peça única" slot="PECA_UNICA" selecionadas={ids(escolha.unica)} onEscolher={(p) => alternarUnico("unica", p)} />
        ) : (
          <>
            <Carrossel titulo="Parte de cima" slot="TOPO" selecionadas={ids(escolha.topo)} onEscolher={(p) => alternarUnico("topo", p)} />
            <Carrossel titulo="Parte de baixo" slot="BASE" selecionadas={ids(escolha.base)} onEscolher={(p) => alternarUnico("base", p)} />
          </>
        )}
        <Carrossel titulo="Calçado" slot="CALCADO" selecionadas={ids(escolha.calcado)} onEscolher={(p) => alternarUnico("calcado", p)} />
        <Carrossel titulo="Terceira peça" ajuda="opcional" slot="TERCEIRA_PECA" selecionadas={ids(escolha.terceira)} onEscolher={(p) => alternarUnico("terceira", p)} />
        <Carrossel titulo="Bolsa" ajuda="opcional" slot="BOLSA" selecionadas={ids(escolha.bolsa)} onEscolher={(p) => alternarUnico("bolsa", p)} />
        <Carrossel
          titulo="Acessórios"
          ajuda={`até ${MAX_ACESSORIOS} · ${escolha.acessorios.length} escolhido${escolha.acessorios.length === 1 ? "" : "s"}`}
          slot="ACESSORIO"
          selecionadas={escolha.acessorios.map((a) => a.id)}
          onEscolher={alternarAcessorio}
        />
        <p className="px-1 text-xs text-tinta/55">
          Sem tempo de montar? Toque em Sugerir: o app propõe looks pelas ocasiões e pelo seu gosto de cores.
        </p>
      </div>

      <div className="sticky bottom-(--barra) after:absolute after:inset-x-0 after:top-full after:h-(--barra) after:bg-creme flex items-center gap-3 bg-creme/95 px-5 pb-3 pt-3 backdrop-blur">
        <p className="min-w-0 flex-1 text-sm text-tinta/70">{falta ?? "Look completo"}</p>
        <Botao className="min-w-40" disabled={!!falta} onClick={() => setSalvando(true)}>
          Salvar look
        </Botao>
      </div>

      <Sheet aberto={salvando} onFechar={() => setSalvando(false)} titulo={inicial ? "Atualizar look" : "Salvar look"}>
        <div className="flex flex-col gap-5">
          <div>
            <p className="mb-2 text-sm text-tinta/70">Ocasião</p>
            <div className="flex flex-wrap gap-2">
              {ocasioes.data?.map((o) => (
                <Chip
                  key={o.id}
                  ativo={ocasioesEscolhidas.includes(o.id)}
                  onClick={() =>
                    setOcasioesEscolhidas((l) => (l.includes(o.id) ? l.filter((x) => x !== o.id) : [...l, o.id]))
                  }
                >
                  {o.nome}
                </Chip>
              ))}
            </div>
          </div>
          {erro && <Erro mensagem={erro} />}
          <Botao onClick={confirmar} disabled={salvar.isPending}>
            {salvar.isPending ? "Salvando…" : "Salvar"}
          </Botao>
        </div>
      </Sheet>
    </>
  );
}

function Tela() {
  const editar = useSearchParams().get("editar");
  const editarId = editar ? Number(editar) : null;
  const look = useLook(editarId);

  if (editarId !== null) {
    if (look.isPending) return <Carregando />;
    if (look.isError || !look.data) {
      return (
        <>
          <CabecalhoTela titulo="Editar look" voltar="/looks" />
          <div className="p-5">
            <Erro mensagem={mensagemDeErro(look.error)} />
          </div>
        </>
      );
    }
    return (
      <>
        <CabecalhoTela titulo="Editar look" voltar={`/looks/${editarId}`} />
        <Montador key={look.data.id} inicial={look.data} />
      </>
    );
  }

  return (
    <>
      <CabecalhoTela
        titulo="Montar"
        acao={
          <div className="flex gap-2">
            <Link href="/looks" className="flex h-11 items-center whitespace-nowrap rounded-full border border-borda bg-cartao px-4 text-sm">
              Meus looks
            </Link>
            <Link href="/sugerir" className="flex h-11 items-center whitespace-nowrap rounded-full bg-vinho px-4 text-sm font-medium text-sobre-vinho">
              Sugerir
            </Link>
          </div>
        }
      />
      <Montador />
    </>
  );
}

export default function Montar() {
  return (
    <Suspense fallback={<Carregando />}>
      <Tela />
    </Suspense>
  );
}
