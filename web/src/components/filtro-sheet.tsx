"use client";

import { useState } from "react";
import { Botao, Chip, Sheet } from "@/components/ui";
import { useCatalogo, useEtiquetas } from "@/lib/queries";
import { SLOTS, SLOT_ROTULO, type FiltroPecas, type Slot } from "@/lib/types";

const NIVEIS = [1, 2, 3, 4, 5];

function Grupo({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return (
    <section className="mb-4">
      <h3 className="mb-2 text-sm text-tinta/70">{titulo}</h3>
      <div className="rolagem-horizontal -mx-1 flex gap-2 overflow-x-auto px-1 pb-1">{children}</div>
    </section>
  );
}

/** Folha de filtros. Edita uma copia e so aplica ao tocar em "Aplicar". */
export function FiltroSheet({
  aberto,
  inicial,
  onFechar,
  onAplicar,
}: {
  aberto: boolean;
  inicial: FiltroPecas;
  onFechar: () => void;
  onAplicar: (f: FiltroPecas) => void;
}) {
  const [f, setF] = useState<FiltroPecas>(inicial);
  const categorias = useCatalogo("categorias");
  const cores = useCatalogo("cores");
  const estampas = useCatalogo("estampas");
  const tecidos = useCatalogo("tecidos");
  const mangas = useCatalogo("comprimentos-manga");
  const etiquetas = useEtiquetas();

  const alternar = <K extends keyof FiltroPecas>(chave: K, valor: FiltroPecas[K]) =>
    setF((atual) => ({ ...atual, [chave]: atual[chave] === valor ? undefined : valor }));

  const alternarEtiqueta = (id: number) =>
    setF((atual) => {
      const lista = atual.etiquetas ?? [];
      const nova = lista.includes(id) ? lista.filter((x) => x !== id) : [...lista, id];
      return { ...atual, etiquetas: nova.length ? nova : undefined };
    });

  return (
    <Sheet aberto={aberto} onFechar={onFechar} titulo="Filtrar peças">
      <Grupo titulo="Categoria">
        {categorias.data?.map((c) => (
          <Chip key={c.id} ativo={f.categoria === c.id} onClick={() => alternar("categoria", c.id)}>
            {c.nome}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Posição no look">
        {SLOTS.map((s: Slot) => (
          <Chip key={s} ativo={f.slot === s} onClick={() => alternar("slot", s)}>
            {SLOT_ROTULO[s]}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Cor">
        {cores.data?.map((c) => (
          <Chip key={c.id} ativo={f.corPrimaria === c.id} onClick={() => alternar("corPrimaria", c.id)}>
            <span
              aria-hidden
              className="mr-2 inline-block h-3 w-3 rounded-full border border-black/20 align-middle"
              style={{ backgroundColor: c.hex }}
            />
            {c.nome}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Comprimento da manga">
        {mangas.data?.map((m) => (
          <Chip key={m.id} ativo={f.comprimentoManga === m.id} onClick={() => alternar("comprimentoManga", m.id)}>
            {m.nome}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Estampa">
        {estampas.data?.map((e) => (
          <Chip key={e.id} ativo={f.estampa === e.id} onClick={() => alternar("estampa", e.id)}>
            {e.nome}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Tecido">
        {tecidos.data?.map((t) => (
          <Chip key={t.id} ativo={f.tecido === t.id} onClick={() => alternar("tecido", t.id)}>
            {t.nome}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Formalidade mínima (1 pijama, 5 cerimônia)">
        {NIVEIS.map((n) => (
          <Chip key={n} ativo={f.formalidadeMin === n} onClick={() => alternar("formalidadeMin", n)}>
            {n}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Formalidade máxima">
        {NIVEIS.map((n) => (
          <Chip key={n} ativo={f.formalidadeMax === n} onClick={() => alternar("formalidadeMax", n)}>
            {n}
          </Chip>
        ))}
      </Grupo>
      <Grupo titulo="Faixa térmica (1 ventilada, 5 agasalho)">
        {NIVEIS.map((n) => (
          <Chip key={n} ativo={f.faixaTermica === n} onClick={() => alternar("faixaTermica", n)}>
            {n}
          </Chip>
        ))}
      </Grupo>
      {!!etiquetas.data?.length && (
        <Grupo titulo="Etiquetas (a peça precisa ter todas)">
          {etiquetas.data.map((e) => (
            <Chip key={e.id} ativo={!!f.etiquetas?.includes(e.id)} onClick={() => alternarEtiqueta(e.id)}>
              {e.nome}
            </Chip>
          ))}
        </Grupo>
      )}
      <div className="sticky bottom-0 flex gap-2 bg-creme pt-2">
        <Botao
          variante="secundario"
          className="flex-1"
          onClick={() => setF({ busca: f.busca, disponivel: f.disponivel })}
        >
          Limpar
        </Botao>
        <Botao className="flex-1" onClick={() => onAplicar(f)}>
          Aplicar
        </Botao>
      </div>
    </Sheet>
  );
}
