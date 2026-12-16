"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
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
  Vazio,
  mensagemDeErro,
} from "@/components/ui";
import { useAtivarCatalogo, useCatalogo, useExcluirCatalogo, useSalvarCatalogo } from "@/lib/queries";
import { SLOTS, SLOT_ROTULO, type CatalogoCorpo, type ItemCatalogo, type RotaCatalogo, type Slot } from "@/lib/types";

const TITULOS: Record<RotaCatalogo, string> = {
  categorias: "Categorias",
  cores: "Cores",
  estampas: "Estampas",
  tecidos: "Tecidos",
  "comprimentos-manga": "Comprimentos de manga",
};

function FormItem({
  rota,
  item,
  aoSalvar,
  aoFechar,
}: {
  rota: RotaCatalogo;
  item?: ItemCatalogo;
  aoSalvar: (corpo: CatalogoCorpo) => Promise<void>;
  aoFechar: () => void;
}) {
  const [nome, setNome] = useState(item?.nome ?? "");
  const [slot, setSlot] = useState<Slot | undefined>(item?.slotPadrao);
  const [hex, setHex] = useState(item?.hex ?? "#808080");
  const [neutra, setNeutra] = useState(item?.neutra ?? false);
  const [aberto, setAberto] = useState(item?.calcadoAberto ?? false);
  const [ordem, setOrdem] = useState(item?.ordem?.toString() ?? "");
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  async function enviar(e: React.FormEvent) {
    e.preventDefault();
    setErro(null);
    if (!nome.trim()) return setErro("Informe o nome");
    if (rota === "categorias" && !slot) return setErro("Escolha a posição padrão da categoria");
    setEnviando(true);
    try {
      await aoSalvar({
        nome: nome.trim(),
        slotPadrao: rota === "categorias" ? slot : undefined,
        hex: rota === "cores" ? hex : undefined,
        neutra: rota === "cores" ? neutra : undefined,
        calcadoAberto: rota === "categorias" && slot === "CALCADO" ? aberto : undefined,
        ordem: rota === "comprimentos-manga" && ordem ? Number(ordem) : undefined,
      });
      aoFechar();
    } catch (e2) {
      setErro(mensagemDeErro(e2));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form onSubmit={enviar} className="flex flex-col gap-4" noValidate>
      <Campo rotulo="Nome">
        <input value={nome} onChange={(e) => setNome(e.target.value)} maxLength={80} className={CLASSE_INPUT} autoFocus />
      </Campo>

      {rota === "categorias" && (
        <div className="flex flex-col gap-2">
          <h3 className="text-sm font-medium text-tinta/80">Posição padrão no look</h3>
          <div className="flex flex-wrap gap-2">
            {SLOTS.map((s) => (
              <Chip key={s} ativo={slot === s} onClick={() => setSlot(s)}>
                {SLOT_ROTULO[s]}
              </Chip>
            ))}
          </div>
          {slot === "CALCADO" && (
            <label className="mt-1 flex min-h-12 items-start gap-3 py-2">
              <input type="checkbox" checked={aberto} onChange={(e) => setAberto(e.target.checked)} className="mt-0.5 h-6 w-6 shrink-0 accent-vinho" />
              <span className="text-base">
                Calçado aberto
                <span className="block text-xs leading-relaxed text-tinta/55">
                  Sandália, chinelo, rasteira… Ocasiões que exigem calçado fechado, como o escritório, não sugerem estas peças.
                </span>
              </span>
            </label>
          )}
        </div>
      )}

      {rota === "cores" && (
        <>
          <Campo rotulo="Cor">
            <div className="flex gap-2">
              <input
                type="color"
                value={hex}
                onChange={(e) => setHex(e.target.value.toUpperCase())}
                aria-label="Escolher cor"
                className="h-14 w-16 rounded-2xl border-2 border-borda bg-cartao p-1.5"
              />
              <input value={hex} onChange={(e) => setHex(e.target.value)} maxLength={7} className={CLASSE_INPUT} />
            </div>
          </Campo>
          <label className="flex h-12 items-center gap-3">
            <input type="checkbox" checked={neutra} onChange={(e) => setNeutra(e.target.checked)} className="h-6 w-6 accent-vinho" />
            <span className="text-base">Cor neutra (combina com tudo, exceto o que você marcou)</span>
          </label>
        </>
      )}

      {rota === "comprimentos-manga" && (
        <Campo rotulo="Ordem (do mais curto ao mais longo)">
          <input
            value={ordem}
            onChange={(e) => setOrdem(e.target.value.replace(/\D/g, ""))}
            inputMode="numeric"
            placeholder={item ? undefined : "Deixe vazio para colocar no fim"}
            className={CLASSE_INPUT}
          />
        </Campo>
      )}

      {erro && <Erro mensagem={erro} />}
      <Botao type="submit" disabled={enviando}>
        {enviando ? "Salvando…" : "Salvar"}
      </Botao>
    </form>
  );
}

export default function PaginaCatalogo() {
  const { rota: rotaUrl } = useParams<{ rota: string }>();
  const rota = rotaUrl as RotaCatalogo;
  const valida = rota in TITULOS;
  const lista = useCatalogo(valida ? rota : "categorias", true);
  const salvar = useSalvarCatalogo(valida ? rota : "categorias");
  const ativar = useAtivarCatalogo(valida ? rota : "categorias");
  const excluir = useExcluirCatalogo(valida ? rota : "categorias");
  const [apagando, setApagando] = useState<ItemCatalogo | null>(null);
  const [editando, setEditando] = useState<ItemCatalogo | "novo" | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  if (!valida) {
    return (
      <>
        <CabecalhoTela titulo="Catálogo" voltar="/mais" />
        <Vazio titulo="Lista não encontrada">
          <Link href="/mais" className="text-vinho">
            Voltar
          </Link>
        </Vazio>
      </>
    );
  }

  async function alternarAtivo(item: ItemCatalogo) {
    setErro(null);
    try {
      await ativar.mutateAsync({ id: item.id, ativo: !item.ativo });
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  return (
    <>
      <CabecalhoTela
        titulo={TITULOS[rota]}
        voltar="/mais"
        acao={
          <button
            type="button"
            aria-label="Novo valor"
            onClick={() => setEditando("novo")}
            className="flex h-11 w-11 items-center justify-center rounded-full bg-vinho text-sobre-vinho"
          >
            <IconeMais width={22} height={22} />
          </button>
        }
      />
      <div className="flex flex-col gap-4 px-5 py-2">
        <p className="px-1 text-xs leading-relaxed text-tinta/55">
          Desligar tira o valor do cadastro novo e mantém nas peças antigas. Apagar remove de vez, e só é possível se
          nenhuma peça usar o valor.
        </p>
        {erro && <Erro mensagem={erro} />}
        {lista.isPending ? (
          <Carregando />
        ) : lista.isError ? (
          <Erro mensagem={mensagemDeErro(lista.error)} />
        ) : (
          <ul className={`${CLASSE_CARTAO} overflow-hidden`}>
            {lista.data.map((item) => (
              <li
                key={item.id}
                className="flex min-h-[4.25rem] items-center gap-3 border-b border-linha/70 pl-5 pr-2 last:border-0"
              >
                {item.hex && (
                  <span
                    aria-hidden
                    className="h-7 w-7 shrink-0 rounded-full border border-black/15"
                    style={{ backgroundColor: item.hex }}
                  />
                )}
                <button
                  type="button"
                  onClick={() => setEditando(item)}
                  className={`min-w-0 flex-1 py-3 text-left ${item.ativo ? "" : "opacity-45"}`}
                >
                  <span className="block truncate text-base">{item.nome}</span>
                  <span className="block truncate text-xs text-tinta/55">
                    {[
                      item.slotPadrao && SLOT_ROTULO[item.slotPadrao],
                      item.neutra && "neutra",
                      item.calcadoAberto && "calçado aberto",
                      !item.ativo && "desligada",
                    ]
                      .filter(Boolean)
                      .join(" · ")}
                  </span>
                </button>
                <Interruptor ligado={item.ativo} rotulo={`${item.nome} ativo`} onChange={() => alternarAtivo(item)} />
                <button
                  type="button"
                  aria-label={`Apagar ${item.nome}`}
                  onClick={() => setApagando(item)}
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
        texto="será apagado de vez. Isso não pode ser desfeito."
        onFechar={() => setApagando(null)}
        onConfirmar={async () => {
          if (apagando) await excluir.mutateAsync(apagando.id);
        }}
      />
      <Sheet
        aberto={editando !== null}
        onFechar={() => setEditando(null)}
        titulo={editando === "novo" ? "Novo valor" : "Editar valor"}
      >
        {editando !== null && (
          <FormItem
            key={editando === "novo" ? "novo" : editando.id}
            rota={rota}
            item={editando === "novo" ? undefined : editando}
            aoFechar={() => setEditando(null)}
            aoSalvar={async (corpo) => {
              await salvar.mutateAsync({ id: editando === "novo" ? undefined : editando.id, corpo });
            }}
          />
        )}
      </Sheet>
    </>
  );
}
