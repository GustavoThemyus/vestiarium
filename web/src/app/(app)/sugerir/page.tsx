"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Colagem, Miniatura } from "@/components/colagem";
import { Botao, CabecalhoTela, CLASSE_CARTAO, Carregando, Chip, Erro, Interruptor, Sheet, mensagemDeErro } from "@/components/ui";
import { previsaoDeHoje } from "@/lib/clima";
import { useCatalogo, useOcasioes, usePecas, useRecusarLook, useSalvarLook, useSugerir } from "@/lib/queries";
import type { LookProposto, Peca, Sugestao } from "@/lib/types";

function CartaoDoLook({
  look,
  indice,
  ocasiaoIds,
  aoDescartar,
}: {
  look: LookProposto;
  indice: number;
  ocasiaoIds: number[];
  aoDescartar: () => void;
}) {
  const router = useRouter();
  const salvar = useSalvarLook();
  const [erro, setErro] = useState<string | null>(null);

  async function salvarLook() {
    setErro(null);
    try {
      const salvo = await salvar.mutateAsync({ corpo: { ocasiaoIds, pecaIds: look.itens.map((p) => p.id) } });
      router.push(`/looks/${salvo.id}`);
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  return (
    <article className={`${CLASSE_CARTAO} p-2`} aria-label={`Opção ${indice + 1}`}>
      <div className="rounded-[1.25rem] bg-creme p-2">
        <Colagem itens={look.itens} />
      </div>
      <div className="flex flex-col gap-3 px-3 pb-3 pt-3">
        <div className="flex items-baseline justify-between gap-3">
          <h2 className="text-base font-medium">Opção {indice + 1}</h2>
          <span className="text-sm text-tinta/60">{look.pontuacao} {look.pontuacao === 1 ? "ponto" : "pontos"}</span>
        </div>

        <p className="text-xs leading-relaxed text-tinta/65">
          {look.formalidade != null && <>Formalidade {look.formalidade}. </>}
          {look.faixaSemTerceira != null && (
            <>
              Sem a terceira peça: faixa {look.faixaSemTerceira}
              {look.faixaComTerceira != null && <>; com ela: faixa {look.faixaComTerceira}</>}.
            </>
          )}
        </p>

        {look.alertas.length > 0 && (
          <ul role="status" className="flex flex-col gap-1 rounded-2xl bg-amber-50 dark:bg-amber-950/50 px-4 py-3 text-xs text-amber-900 dark:text-amber-100">
            {look.alertas.map((a) => (
              <li key={a}>{a}</li>
            ))}
          </ul>
        )}

        <details className="rounded-2xl bg-creme px-4">
          <summary className="flex min-h-11 cursor-pointer items-center text-sm">Por que este look?</summary>
          <ul className="flex flex-col gap-1.5 pb-3 text-xs leading-relaxed text-tinta/75">
            {look.motivos.length === 0 ? (
              <li>Você ainda não marcou preferência para estas peças. Ele passou nas regras do dia.</li>
            ) : (
              look.motivos.map((m) => <li key={m}>{m}</li>)
            )}
          </ul>
        </details>

        {erro && <Erro mensagem={erro} />}
        <div className="flex gap-2">
          <Botao className="flex-1" onClick={salvarLook} disabled={salvar.isPending}>
            {salvar.isPending ? "Salvando…" : "Salvar look"}
          </Botao>
          <Botao variante="secundario" onClick={aoDescartar}>
            Descartar
          </Botao>
        </div>
      </div>
    </article>
  );
}

function EscolherPeca({ aberto, aoFechar, aoEscolher }: { aberto: boolean; aoFechar: () => void; aoEscolher: (p: Peca) => void }) {
  const pecas = usePecas({ disponivel: true });
  const itens = pecas.data?.pages.flatMap((p) => p.itens) ?? [];
  return (
    <Sheet aberto={aberto} onFechar={aoFechar} titulo="Fixar uma peça">
      {pecas.isPending ? (
        <Carregando />
      ) : itens.length === 0 ? (
        <p className="text-sm text-tinta/60">Nenhuma peça disponível.</p>
      ) : (
        <div className="flex flex-col gap-3">
          <ul className="grid grid-cols-3 gap-2.5">
            {itens.map((p) => (
              <li key={p.id}>
                <button type="button" onClick={() => aoEscolher(p)} className="block w-full" aria-label={p.nome ?? "Peça"}>
                  <Miniatura
                    peca={{ id: p.id, nome: p.nome, slot: p.slot, categoriaId: p.categoriaId, corPrimariaId: p.corPrimariaId, fotoUrl: p.fotoUrl ?? null, disponivel: p.disponivel }}
                    className="aspect-[4/5]"
                    rotulo
                  />
                </button>
              </li>
            ))}
          </ul>
          {pecas.hasNextPage && (
            <Botao variante="secundario" onClick={() => pecas.fetchNextPage()} disabled={pecas.isFetchingNextPage}>
              {pecas.isFetchingNextPage ? "Carregando…" : "Ver mais"}
            </Botao>
          )}
        </div>
      )}
    </Sheet>
  );
}

export default function Sugerir() {
  const ocasioes = useOcasioes();
  const categorias = useCatalogo("categorias");
  const sugerir = useSugerir();
  const recusar = useRecusarLook();

  const [escolhidas, setEscolhidas] = useState<number[]>([]);
  const [terceira, setTerceira] = useState(false);
  const [semCategorias, setSemCategorias] = useState<number[]>([]);
  const [acessorios, setAcessorios] = useState(true);
  const [clima, setClima] = useState(false);
  const [avisoClima, setAvisoClima] = useState<string | null>(null);
  const [fixa, setFixa] = useState<Peca | null>(null);
  const [escolhendo, setEscolhendo] = useState(false);
  const [resultado, setResultado] = useState<Sugestao | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  const alternar = (lista: number[], id: number) => (lista.includes(id) ? lista.filter((x) => x !== id) : [...lista, id]);

  async function gerar() {
    setErro(null);
    setAvisoClima(null);
    let previsao: { maxima: number; minima: number } | null = null;
    if (clima) {
      try {
        previsao = await previsaoDeHoje();
      } catch (e) {
        setAvisoClima(`${e instanceof Error ? e.message : "Sem previsão."} Sugeri sem considerar o clima.`);
      }
    }
    try {
      setResultado(
        await sugerir.mutateAsync({
          ocasiaoIds: escolhidas,
          temperaturaMaximaC: previsao?.maxima,
          temperaturaMinimaC: previsao?.minima,
          pecaFixaIds: fixa ? [fixa.id] : undefined,
          excluirCategoriaIds: semCategorias.length ? semCategorias : undefined,
          exigirTerceiraPeca: terceira || undefined,
          incluirAcessorios: acessorios ? undefined : false,
        }),
      );
    } catch (e) {
      setResultado(null);
      setErro(mensagemDeErro(e));
    }
  }

  // RN-22: descartar também ensina: as combinações de cor do look recusado perdem 1 na contagem
  const descartar = (i: number) => {
    const look = resultado?.looks[i];
    if (look) recusar.mutate(look.itens.map((p) => p.id));
    setResultado((r) => (r ? { ...r, looks: r.looks.filter((_, j) => j !== i) } : r));
  };

  return (
    <>
      <CabecalhoTela titulo="Sugerir looks" voltar="/montar" />
      <div className="flex flex-col gap-3 px-5 pb-8 pt-1">
        <section aria-label="Ocasião" className={`${CLASSE_CARTAO} flex flex-col gap-3 p-5`}>
          <h2 className="text-base font-medium">Para quando?</h2>
          {ocasioes.isPending ? (
            <p className="text-sm text-tinta/55">Carregando…</p>
          ) : (
            <div className="flex flex-wrap gap-2">
              {ocasioes.data?.map((o) => (
                <Chip key={o.id} ativo={escolhidas.includes(o.id)} onClick={() => setEscolhidas((l) => alternar(l, o.id))}>
                  {o.nome}
                </Chip>
              ))}
            </div>
          )}
          <p className="text-xs leading-relaxed text-tinta/55">
            {escolhidas.length > 1
              ? "Com mais de uma ocasião, só aparece look que atende todas ao mesmo tempo."
              : "Só entram peças disponíveis, que respeitam o dress code da ocasião e o seu gosto de cores."}
          </p>
        </section>

        <details className={`${CLASSE_CARTAO} px-5`}>
          <summary className="flex h-14 cursor-pointer items-center text-base font-medium">Ajustes (opcional)</summary>
          <div className="flex flex-col gap-5 pb-5">
            <div className="flex items-center justify-between gap-3">
              <span className="text-base">Exigir terceira peça</span>
              <Interruptor ligado={terceira} onChange={setTerceira} rotulo="Exigir terceira peça" />
            </div>

            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between gap-3">
                <span className="text-base">Incluir acessórios</span>
                <Interruptor ligado={acessorios} onChange={setAcessorios} rotulo="Incluir acessórios" />
              </div>
              <p className="text-xs leading-relaxed text-tinta/55">Completa o look com até 2 acessórios que combinam. Desligado, só entra o que você fixar.</p>
            </div>

            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between gap-3">
                <span className="text-base">Considerar o clima de hoje</span>
                <Interruptor ligado={clima} onChange={setClima} rotulo="Considerar o clima de hoje" />
              </div>
              <p className="text-xs leading-relaxed text-tinta/55">
                Usa a previsão do dia (Open-Meteo) pela sua localização aproximada. Calor tira peça pesada; frio pede terceira peça.
              </p>
            </div>

            <div className="flex flex-col gap-2">
              <h3 className="text-sm text-tinta/70">Fixar uma peça</h3>
              {fixa ? (
                <div className="flex items-center gap-3">
                  <Miniatura
                    peca={{ id: fixa.id, nome: fixa.nome, slot: fixa.slot, categoriaId: fixa.categoriaId, corPrimariaId: fixa.corPrimariaId, fotoUrl: fixa.fotoUrl ?? null, disponivel: fixa.disponivel }}
                    className="h-16 w-14 shrink-0"
                  />
                  <span className="min-w-0 flex-1 truncate text-sm">{fixa.nome ?? "Peça escolhida"}</span>
                  <Botao variante="fantasma" tamanho="pequeno" onClick={() => setFixa(null)}>
                    Tirar
                  </Botao>
                </div>
              ) : (
                <Botao variante="secundario" onClick={() => setEscolhendo(true)}>
                  Escolher peça
                </Botao>
              )}
            </div>

            <div className="flex flex-col gap-2">
              <h3 className="text-sm text-tinta/70">Sem estas categorias</h3>
              <div className="flex flex-wrap gap-2">
                {categorias.data?.map((c) => (
                  <Chip key={c.id} ativo={semCategorias.includes(c.id)} onClick={() => setSemCategorias((l) => alternar(l, c.id))}>
                    {c.nome}
                  </Chip>
                ))}
              </div>
            </div>
          </div>
        </details>

        <Botao onClick={gerar} disabled={escolhidas.length === 0 || sugerir.isPending}>
          {sugerir.isPending ? "Pensando…" : resultado ? "Gerar outras opções" : "Sugerir looks"}
        </Botao>
        {escolhidas.length === 0 && <p className="px-1 text-xs text-tinta/55">Escolha ao menos uma ocasião.</p>}
        {erro && <Erro mensagem={erro} />}
        {avisoClima && (
          <p role="status" className="rounded-2xl bg-amber-50 dark:bg-amber-950/50 px-4 py-3 text-xs text-amber-900 dark:text-amber-100">
            {avisoClima}
          </p>
        )}

        {resultado && (
          <div className="flex flex-col gap-3" aria-live="polite">
            {resultado.clima && <p className="px-1 text-xs leading-relaxed text-tinta/65">{resultado.clima}.</p>}
            {resultado.looks.length === 0 ? (
              <div className={`${CLASSE_CARTAO} flex flex-col gap-2 p-5`}>
                <h2 className="text-base font-medium">Nenhum look desta vez</h2>
                <ul className="flex flex-col gap-1.5 text-sm text-tinta/70">
                  {resultado.avisos.map((a) => (
                    <li key={a}>{a}</li>
                  ))}
                </ul>
              </div>
            ) : (
              resultado.looks.map((l, i) => (
                <CartaoDoLook
                  key={l.itens.map((p) => p.id).join("-")}
                  look={l}
                  indice={i}
                  ocasiaoIds={escolhidas}
                  aoDescartar={() => descartar(i)}
                />
              ))
            )}
            {resultado.looks.length > 0 && (
              <p className="px-1 text-xs leading-relaxed text-tinta/55">
                Descartar ensina o app: combinações de cor que você recusa perdem pontos nas próximas sugestões.
              </p>
            )}
          </div>
        )}
      </div>
      <EscolherPeca
        aberto={escolhendo}
        aoFechar={() => setEscolhendo(false)}
        aoEscolher={(p) => {
          setFixa(p);
          setEscolhendo(false);
        }}
      />
    </>
  );
}
