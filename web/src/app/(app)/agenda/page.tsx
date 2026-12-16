"use client";

import { useState } from "react";
import { Colagem } from "@/components/colagem";
import { IconeFechar } from "@/components/icones";
import { Botao, CabecalhoTela, CLASSE_CARTAO, Carregando, Erro, Sheet, Vazio, mensagemDeErro } from "@/components/ui";
import { rotuloDia } from "@/lib/datas";
import { useAgenda, useAgendar, useLooks, useOcasioes, useRemoverDaAgenda } from "@/lib/queries";
import type { AgendaDia } from "@/lib/types";
import Link from "next/link";

function Dia({ dia, onEscolher }: { dia: AgendaDia; onEscolher: () => void }) {
  const remover = useRemoverDaAgenda();
  const ocasioes = useOcasioes(true);
  const { principal, secundario } = rotuloDia(dia.data);
  const nomes = dia.ocasiaoIds.map((id) => ocasioes.data?.find((o) => o.id === id)?.nome).filter(Boolean);
  const usadas = dia.look?.itens.filter((p) => !p.disponivel).length ?? 0;

  return (
    <li className={`${CLASSE_CARTAO} flex items-center gap-4 p-3 pr-4`}>
      <div className="w-[4.5rem] shrink-0 pl-2">
        <p className="titulo-serif text-xl leading-tight">{principal}</p>
        <p className="text-xs text-tinta/55">{secundario}</p>
      </div>
      {dia.look ? (
        <>
          <Link href={`/looks/${dia.look.id}`} className="flex min-w-0 flex-1 items-center gap-3">
            <div className="w-[4.5rem] shrink-0 rounded-2xl bg-creme p-1.5">
              <Colagem itens={dia.look.itens} />
            </div>
            <span className="min-w-0">
              <span className="line-clamp-2 text-sm font-medium">{dia.look.nome ?? "Look sem nome"}</span>
              <span className="block truncate text-xs text-tinta/55">{nomes.join(" · ") || `${dia.look.itens.length} peças`}</span>
              {usadas > 0 && <span className="block text-xs text-vinho">{usadas === 1 ? "1 peça em uso agora" : `${usadas} peças em uso agora`}</span>}
            </span>
          </Link>
          <button
            type="button"
            aria-label={`Tirar o look de ${principal}`}
            disabled={remover.isPending}
            onClick={() => remover.mutate(dia.data)}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-creme"
          >
            <IconeFechar width={18} height={18} />
          </button>
        </>
      ) : (
        <button type="button" onClick={onEscolher} className="flex h-16 flex-1 items-center justify-center rounded-2xl border-2 border-dashed border-borda text-sm text-tinta/60">
          Dia livre · escolher look
        </button>
      )}
    </li>
  );
}

export default function Agenda() {
  const agenda = useAgenda();
  const looks = useLooks();
  const agendar = useAgendar();
  const [escolhendo, setEscolhendo] = useState<string | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  async function escolher(lookId: number) {
    if (!escolhendo) return;
    setErro(null);
    try {
      await agendar.mutateAsync({ data: escolhendo, lookId });
      setEscolhendo(null);
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  const validos = looks.data?.filter((l) => !l.incompleto) ?? [];

  return (
    <>
      <CabecalhoTela titulo="Agenda" />
      <div className="flex flex-col gap-3 px-5 py-2">
        <p className="px-1 text-xs text-tinta/55">Próximos 30 dias. Agendar não deixa as peças indisponíveis hoje.</p>
        {erro && !escolhendo && <Erro mensagem={erro} />}
        {agenda.isPending ? (
          <Carregando />
        ) : agenda.isError ? (
          <Erro mensagem={mensagemDeErro(agenda.error)} />
        ) : (
          <ul className="flex flex-col gap-3">
            {agenda.data.map((d) => (
              <Dia key={d.data} dia={d} onEscolher={() => { setErro(null); setEscolhendo(d.data); }} />
            ))}
          </ul>
        )}
      </div>

      <Sheet aberto={!!escolhendo} onFechar={() => setEscolhendo(null)} titulo="Escolher look">
        <div className="flex flex-col gap-3">
          {erro && <Erro mensagem={erro} />}
          {looks.isPending ? (
            <Carregando />
          ) : validos.length === 0 ? (
            <Vazio titulo="Nenhum look salvo" texto="Monte e salve um look para poder agendá-lo.">
              <Link href="/montar" className="mt-2 flex h-12 items-center rounded-full bg-vinho px-6 text-sm font-medium text-sobre-vinho">
                Montar um look
              </Link>
            </Vazio>
          ) : (
            <ul className="flex flex-col gap-2">
              {validos.map((l) => (
                <li key={l.id}>
                  <button
                    type="button"
                    disabled={agendar.isPending}
                    onClick={() => escolher(l.id)}
                    className="vidro flex w-full items-center gap-3 rounded-3xl bg-cartao p-3 text-left disabled:opacity-60"
                  >
                    <div className="w-16 shrink-0 rounded-2xl bg-creme p-1">
                      <Colagem itens={l.itens} />
                    </div>
                    <span className="min-w-0 truncate text-sm font-medium">{l.nome ?? "Look sem nome"}</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
          <Botao variante="secundario" onClick={() => setEscolhendo(null)}>
            Cancelar
          </Botao>
        </div>
      </Sheet>
    </>
  );
}
