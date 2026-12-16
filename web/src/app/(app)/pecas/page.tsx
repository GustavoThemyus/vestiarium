"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { FiltroSheet } from "@/components/filtro-sheet";
import { PecaCard } from "@/components/peca-card";
import { Botao, CabecalhoTela, Carregando, Chip, Erro, Vazio, mensagemDeErro } from "@/components/ui";
import { filtroDeUrl, filtroParaQuery } from "@/lib/filtros";
import { useCatalogo, useEtiquetas, usePecas } from "@/lib/queries";
import { IconeBusca, IconeFiltro, IconeMais } from "@/components/icones";
import { SLOT_ROTULO, type FiltroPecas } from "@/lib/types";

function Grade() {
  const router = useRouter();
  const params = useSearchParams();
  const filtro = filtroDeUrl(params);
  const [aberto, setAberto] = useState(false);
  // a folha recomeca do filtro da URL cada vez que abre
  const [versao, setVersao] = useState(0);

  const pecas = usePecas(filtro);
  const categorias = useCatalogo("categorias", true);
  const cores = useCatalogo("cores", true);
  const estampas = useCatalogo("estampas", true);
  const tecidos = useCatalogo("tecidos", true);
  const mangas = useCatalogo("comprimentos-manga", true);
  const etiquetas = useEtiquetas();

  const aplicar = (f: FiltroPecas) => router.replace(`/pecas${filtroParaQuery(f)}`);
  const nome = (lista: { id: number; nome: string }[] | undefined, id: number) =>
    lista?.find((x) => x.id === id)?.nome ?? "?";

  // Filtros ativos como chips removiveis um a um (RF-15).
  const ativos: { chave: string; rotulo: string; remover: () => void }[] = [];
  const tirar = (parcial: Partial<FiltroPecas>) => () => aplicar({ ...filtro, ...parcial });
  if (filtro.categoria) ativos.push({ chave: "cat", rotulo: nome(categorias.data, filtro.categoria), remover: tirar({ categoria: undefined }) });
  if (filtro.slot) ativos.push({ chave: "slot", rotulo: SLOT_ROTULO[filtro.slot], remover: tirar({ slot: undefined }) });
  if (filtro.corPrimaria) ativos.push({ chave: "cor", rotulo: nome(cores.data, filtro.corPrimaria), remover: tirar({ corPrimaria: undefined }) });
  if (filtro.comprimentoManga) ativos.push({ chave: "manga", rotulo: `Manga ${nome(mangas.data, filtro.comprimentoManga).toLowerCase()}`, remover: tirar({ comprimentoManga: undefined }) });
  if (filtro.estampa) ativos.push({ chave: "est", rotulo: nome(estampas.data, filtro.estampa), remover: tirar({ estampa: undefined }) });
  if (filtro.tecido) ativos.push({ chave: "tec", rotulo: nome(tecidos.data, filtro.tecido), remover: tirar({ tecido: undefined }) });
  if (filtro.formalidadeMin) ativos.push({ chave: "fmin", rotulo: `Formalidade ≥ ${filtro.formalidadeMin}`, remover: tirar({ formalidadeMin: undefined }) });
  if (filtro.formalidadeMax) ativos.push({ chave: "fmax", rotulo: `Formalidade ≤ ${filtro.formalidadeMax}`, remover: tirar({ formalidadeMax: undefined }) });
  if (filtro.faixaTermica) ativos.push({ chave: "ft", rotulo: `Térmica ${filtro.faixaTermica}`, remover: tirar({ faixaTermica: undefined }) });
  filtro.etiquetas?.forEach((id) =>
    ativos.push({
      chave: `et${id}`,
      rotulo: `#${nome(etiquetas.data, id)}`,
      remover: () => {
        const resto = filtro.etiquetas?.filter((x) => x !== id);
        aplicar({ ...filtro, etiquetas: resto?.length ? resto : undefined });
      },
    }),
  );

  const itens = pecas.data?.pages.flatMap((p) => p.itens) ?? [];
  const total = pecas.data?.pages[0]?.total ?? 0;

  return (
    <>
      <CabecalhoTela
        titulo="Minhas peças"
        acao={
          <Link
            href="/pecas/nova"
            aria-label="Cadastrar peça"
            className="flex h-12 w-12 items-center justify-center rounded-full bg-vinho text-sobre-vinho active:bg-vinho-escuro"
          >
            <IconeMais width={24} height={24} />
          </Link>
        }
      />

      <div className="flex flex-col gap-3 px-5 pt-1">
        <form
          role="search"
          className="relative"
          onSubmit={(e) => {
            e.preventDefault();
            const termo = String(new FormData(e.currentTarget).get("busca") ?? "").trim();
            aplicar({ ...filtro, busca: termo || undefined });
          }}
        >
          <IconeBusca width={20} height={20} className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-tinta/40" />
          <input
            key={filtro.busca ?? ""}
            name="busca"
            type="search"
            defaultValue={filtro.busca ?? ""}
            placeholder="Buscar por nome ou etiqueta"
            className="h-12 w-full rounded-full border border-borda bg-cartao pl-12 pr-4 text-base outline-none placeholder:text-tinta/40 focus:border-vinho focus:ring-1 focus:ring-vinho"
          />
        </form>

        <div className="rolagem-horizontal -mx-5 flex gap-2 overflow-x-auto px-5">
          <Chip
            onClick={() => {
              setVersao((v) => v + 1);
              setAberto(true);
            }}
          >
            <span className="flex items-center gap-2">
              <IconeFiltro width={18} height={18} />
              Filtros{ativos.length ? ` · ${ativos.length}` : ""}
            </span>
          </Chip>
          <Chip
            ativo={!!filtro.disponivel}
            onClick={() => aplicar({ ...filtro, disponivel: filtro.disponivel ? undefined : true })}
          >
            Só disponíveis
          </Chip>
          {ativos.map((a) => (
            <Chip key={a.chave} ativo onRemover={a.remover}>
              {a.rotulo}
            </Chip>
          ))}
          {filtro.busca && (
            <Chip ativo onRemover={() => aplicar({ ...filtro, busca: undefined })}>
              “{filtro.busca}”
            </Chip>
          )}
        </div>
      </div>

      {pecas.isPending ? (
        <Carregando tipo="grade" texto="Carregando suas peças…" className="px-5 pt-4" />
      ) : pecas.isError ? (
        <div className="p-4">
          <Erro mensagem={mensagemDeErro(pecas.error)} />
        </div>
      ) : itens.length === 0 ? (
        <Vazio
          titulo={ativos.length || filtro.busca || filtro.disponivel ? "Nenhuma peça com esses filtros" : "Seu armário está vazio"}
          texto={
            ativos.length || filtro.busca || filtro.disponivel
              ? "Remova algum filtro para ver mais peças."
              : "Cadastre a primeira peça: foto, categoria e pronto."
          }
        >
          {!(ativos.length || filtro.busca || filtro.disponivel) && (
            <Link href="/pecas/nova" className="mt-3 flex h-14 items-center rounded-full bg-vinho px-8 text-[15px] font-medium text-sobre-vinho">
              Cadastrar peça
            </Link>
          )}
        </Vazio>
      ) : (
        <div className="px-5 pb-4 pt-4">
          <p className="mb-3 text-sm text-tinta/55">
            {total} {total === 1 ? "peça" : "peças"}
          </p>
          <ul className="grid grid-cols-2 gap-3">
            {itens.map((p) => (
              <li key={p.id}>
                <PecaCard peca={p} categorias={categorias.data ?? []} cores={cores.data ?? []} />
              </li>
            ))}
          </ul>
          {pecas.hasNextPage && (
            <Botao
              variante="secundario"
              className="mt-4 w-full"
              disabled={pecas.isFetchingNextPage}
              onClick={() => pecas.fetchNextPage()}
            >
              {pecas.isFetchingNextPage ? "Carregando…" : "Carregar mais"}
            </Botao>
          )}
        </div>
      )}

      <FiltroSheet
        key={versao}
        aberto={aberto}
        inicial={filtro}
        onFechar={() => setAberto(false)}
        onAplicar={(f) => {
          setAberto(false);
          aplicar(f);
        }}
      />
    </>
  );
}

export default function PaginaPecas() {
  return (
    <Suspense fallback={<Carregando tipo="tela" />}>
      <Grade />
    </Suspense>
  );
}
