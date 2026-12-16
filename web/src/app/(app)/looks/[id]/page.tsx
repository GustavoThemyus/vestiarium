"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { Colagem } from "@/components/colagem";
import { IconeCoracao } from "@/components/icones";
import { Botao, CabecalhoTela, Campo, CLASSE_CARTAO, CLASSE_INPUT, Carregando, Chip, Erro, Sheet, mensagemDeErro } from "@/components/ui";
import { amanhaIso, hojeIso, maisDiasIso, ULTIMO_DIA_DA_AGENDA } from "@/lib/datas";
import { useSalvarLook, useAgendar, useExcluirLook, useFavoritarLook, useLook, useOcasioes, useUsoDoLook } from "@/lib/queries";

export default function DetalheLook() {
  const { id } = useParams<{ id: string }>();
  const lookId = Number(id);
  const router = useRouter();
  const look = useLook(lookId);
  const ocasioes = useOcasioes(true);
  const favoritar = useFavoritarLook();
  const uso = useUsoDoLook();
  const excluir = useExcluirLook();
  const agendar = useAgendar();
  const salvar = useSalvarLook();
  const [renomeando, setRenomeando] = useState(false);
  const [novoNome, setNovoNome] = useState("");
  const [agendando, setAgendando] = useState(false);
  const [data, setData] = useState(amanhaIso());
  const [confirmando, setConfirmando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [aviso, setAviso] = useState<string | null>(null);

  if (look.isPending) return <Carregando tipo="tela" />;
  if (look.isError || !look.data) {
    return (
      <>
        <CabecalhoTela titulo="Look" voltar="/looks" />
        <div className="p-5">
          <Erro mensagem={mensagemDeErro(look.error)} />
        </div>
      </>
    );
  }
  const l = look.data;
  const todasUsadas = l.itens.length > 0 && l.itens.every((p) => !p.disponivel);
  const nomesOcasiao = l.ocasiaoIds.map((oid) => ocasioes.data?.find((o) => o.id === oid)?.nome).filter(Boolean);

  async function executar(acao: () => Promise<unknown>, sucesso?: string) {
    setErro(null);
    setAviso(null);
    try {
      await acao();
      if (sucesso) setAviso(sucesso);
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  return (
    <>
      <CabecalhoTela
        titulo={l.nome ?? "Look"}
        voltar="/looks"
        acao={
          <button
            type="button"
            aria-label={l.favorito ? "Tirar dos favoritos" : "Favoritar"}
            aria-pressed={l.favorito}
            onClick={() => executar(() => favoritar.mutateAsync({ id: l.id, favorito: !l.favorito }))}
            className="flex h-11 w-11 items-center justify-center rounded-full bg-cartao text-vinho"
          >
            <IconeCoracao cheio={l.favorito} width={22} height={22} />
          </button>
        }
      />
      <div className="flex flex-col gap-5 px-5 py-2">
        {l.incompleto && (
          <div role="alert" className="rounded-3xl bg-red-50 dark:bg-red-950/50 p-4 text-sm">
            Este look perdeu peças porque elas foram excluídas. Edite para escolher outras e voltar a usá-lo.
          </div>
        )}

        <div className={`${CLASSE_CARTAO} p-4`}>
          <div className="mx-auto max-w-[19rem]">
            <Colagem itens={l.itens} rotulos />
          </div>
        </div>

        <div>
          <div className="flex items-start justify-between gap-3">
            <h2 className="titulo-serif text-[1.75rem]">{l.nome ?? "Look sem nome"}</h2>
            {!l.incompleto && (
              <button
                type="button"
                onClick={() => {
                  setNovoNome(l.nome ?? "");
                  setRenomeando(true);
                }}
                className="mt-1.5 shrink-0 rounded-full border border-borda bg-cartao px-4 py-1.5 text-sm"
              >
                {l.nome ? "Renomear" : "Dar nome"}
              </button>
            )}
          </div>
          <p className="mt-1 text-sm text-tinta/55">{nomesOcasiao.join(" · ") || `${l.itens.length} peças`}</p>
        </div>

        {aviso && (
          <p role="status" className="rounded-2xl bg-green-50 dark:bg-green-950/50 px-4 py-3 text-sm text-green-800 dark:text-green-200">
            {aviso}
          </p>
        )}
        {erro && <Erro mensagem={erro} />}

        <div className="flex flex-col gap-2">
          {todasUsadas ? (
            <Botao
              variante="secundario"
              disabled={uso.isPending}
              onClick={() => executar(() => uso.mutateAsync({ id: l.id, usar: false }), "Peças liberadas.")}
            >
              Liberar as peças
            </Botao>
          ) : (
            <Botao
              disabled={uso.isPending || l.incompleto}
              onClick={() => executar(() => uso.mutateAsync({ id: l.id, usar: true }), "Peças marcadas como usadas.")}
            >
              Usei este look
            </Botao>
          )}
          <div className="flex gap-2">
            <Botao variante="secundario" className="flex-1" disabled={l.incompleto} onClick={() => setAgendando(true)}>
              Agendar
            </Botao>
            <Link
              href={`/montar?editar=${l.id}`}
              className="flex h-14 flex-1 items-center justify-center rounded-full border border-borda bg-cartao text-[15px] font-medium"
            >
              Editar
            </Link>
          </div>
        </div>

        {confirmando ? (
          <div className="flex flex-col gap-3 rounded-3xl bg-red-50 dark:bg-red-950/50 p-4">
            <p className="text-sm">Excluir este look? As peças continuam no armário.</p>
            <div className="flex gap-2">
              <Botao variante="secundario" className="flex-1" onClick={() => setConfirmando(false)}>
                Manter
              </Botao>
              <Botao
                variante="perigo"
                className="flex-1"
                disabled={excluir.isPending}
                onClick={() =>
                  executar(async () => {
                    await excluir.mutateAsync(l.id);
                    router.replace("/looks");
                  })
                }
              >
                Excluir
              </Botao>
            </div>
          </div>
        ) : (
          <Botao variante="perigo" onClick={() => setConfirmando(true)}>
            Excluir look
          </Botao>
        )}
      </div>

      <Sheet aberto={renomeando} onFechar={() => setRenomeando(false)} titulo="Nome do look">
        <div className="flex flex-col gap-5">
          <input
            value={novoNome}
            onChange={(e) => setNovoNome(e.target.value)}
            maxLength={120}
            aria-label="Nome do look"
            className={CLASSE_INPUT}
            placeholder="Ex.: Reunião de segunda"
          />
          <Botao
            disabled={salvar.isPending}
            onClick={() =>
              executar(async () => {
                await salvar.mutateAsync({
                  id: l.id,
                  corpo: { nome: novoNome.trim() || undefined, ocasiaoIds: l.ocasiaoIds, pecaIds: l.itens.map((i) => i.id) },
                });
                setRenomeando(false);
              })
            }
          >
            {salvar.isPending ? "Salvando…" : "Salvar nome"}
          </Botao>
        </div>
      </Sheet>

      <Sheet aberto={agendando} onFechar={() => setAgendando(false)} titulo="Agendar look">
        <div className="flex flex-col gap-5">
          <div className="flex gap-2">
            <Chip ativo={data === hojeIso()} onClick={() => setData(hojeIso())}>
              Hoje
            </Chip>
            <Chip ativo={data === amanhaIso()} onClick={() => setData(amanhaIso())}>
              Amanhã
            </Chip>
          </div>
          <Campo rotulo="Data">
            <input type="date" min={hojeIso()} max={maisDiasIso(ULTIMO_DIA_DA_AGENDA)} value={data} onChange={(e) => setData(e.target.value)} className={CLASSE_INPUT} />
          </Campo>
          <p className="text-xs text-tinta/55">Agendar não deixa as peças indisponíveis hoje: elas só contam no dia escolhido.</p>
          <Botao
            disabled={agendar.isPending || !data}
            onClick={() =>
              executar(async () => {
                await agendar.mutateAsync({ data, lookId: l.id });
                setAgendando(false);
                router.push("/agenda");
              })
            }
          >
            {agendar.isPending ? "Agendando…" : "Agendar"}
          </Botao>
        </div>
      </Sheet>
    </>
  );
}
