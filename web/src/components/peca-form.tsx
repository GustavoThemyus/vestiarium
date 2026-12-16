"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { type Resolver, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { IconeCamera, IconeImagem } from "@/components/icones";
import { Carregando, Botao, Campo, CLASSE_INPUT, Chip, Erro, mensagemDeErro } from "@/components/ui";
import { corDominante, corMaisProxima } from "@/lib/cor";
import { finalizarFotoIa, padronizarFoto, prepararFoto, reduzirFoto } from "@/lib/imagem";
import { useCatalogo, useCriarEtiqueta, useEnviarFoto, useEtiquetas, useFotoIaAtiva, useMelhorarFotoIa, useSalvarPeca } from "@/lib/queries";
import { SLOTS, SLOT_ROTULO, type Peca, type PecaCorpo, type Slot } from "@/lib/types";

const esquema = z.object({
  categoriaId: z.number("Escolha a categoria"),
  slot: z.enum(SLOTS).optional(),
  nome: z.string().max(120, "Nome com no máximo 120 caracteres").optional(),
  corPrimariaId: z.number().optional(),
  corSecundariaId: z.number().optional(),
  estampaId: z.number().optional(),
  tecidoId: z.number().optional(),
  comprimentoMangaId: z.number().optional(),
  formalidade: z.number().min(1).max(5).optional(),
  faixaTermica: z.number().min(1).max(5).optional(),
  comprimentoPeca: z.string().max(30).optional(),
  marca: z.string().max(80).optional(),
  vesteSozinha: z.boolean(),
  sozinhaNaoSeAplica: z.boolean(),
  etiquetaIds: z.array(z.number()),
});
type Valores = z.infer<typeof esquema>;

const VAZIO: Partial<Valores> = { vesteSozinha: true, sozinhaNaoSeAplica: false, etiquetaIds: [] };

// Calça, calçado, bolsa e acessório não têm manga e não "vestem sozinhos": o formulário já marca isso.
const SLOTS_SEM_MANGA_NEM_SOZINHA: Slot[] = ["BASE", "CALCADO", "BOLSA", "ACESSORIO"];
const semAcento = (t: string) => t.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

function valoresDe(p: Peca): Partial<Valores> {
  return {
    categoriaId: p.categoriaId ?? undefined,
    slot: p.slot,
    nome: p.nome ?? "",
    corPrimariaId: p.corPrimariaId ?? undefined,
    corSecundariaId: p.corSecundariaId ?? undefined,
    estampaId: p.estampaId ?? undefined,
    tecidoId: p.tecidoId ?? undefined,
    comprimentoMangaId: p.comprimentoMangaId ?? undefined,
    formalidade: p.formalidade ?? undefined,
    faixaTermica: p.faixaTermica ?? undefined,
    comprimentoPeca: p.comprimentoPeca ?? "",
    marca: p.marca ?? "",
    vesteSozinha: p.vesteSozinha,
    sozinhaNaoSeAplica: p.sozinhaNaoSeAplica,
    etiquetaIds: p.etiquetaIds,
  };
}

function Escolha({
  opcoes,
  valor,
  onChange,
  cor,
}: {
  opcoes: { id: number; nome: string; hex?: string }[];
  valor: number | undefined;
  onChange: (id: number | undefined) => void;
  cor?: boolean;
}) {
  return (
    <div className="flex flex-wrap gap-2">
      {opcoes.map((o) => (
        <Chip key={o.id} ativo={valor === o.id} onClick={() => onChange(valor === o.id ? undefined : o.id)}>
          {cor && (
            <span
              aria-hidden
              className="mr-2 inline-block h-3.5 w-3.5 rounded-full border border-black/15 align-middle"
              style={{ backgroundColor: o.hex }}
            />
          )}
          {o.nome}
        </Chip>
      ))}
    </div>
  );
}

function Nivel({ valor, onChange }: { valor: number | undefined; onChange: (n: number | undefined) => void }) {
  return (
    <div className="flex gap-2">
      {[1, 2, 3, 4, 5].map((n) => (
        <button
          key={n}
          type="button"
          onClick={() => onChange(valor === n ? undefined : n)}
          className={`h-12 flex-1 rounded-full border text-base ${
            valor === n ? "border-vinho bg-vinho text-sobre-vinho" : "border-borda bg-cartao"
          }`}
        >
          {n}
        </button>
      ))}
    </div>
  );
}

/**
 * Cadastro rapido (RF-09, RNF-01): foto, categoria e salvar. Todo o resto fica em "Mais detalhes".
 * Na criacao ha "Salvar e cadastrar outra" para fazer varias pecas em sequencia (RF-10).
 */
export function PecaForm({ peca }: { peca?: Peca }) {
  const router = useRouter();
  const editando = !!peca;
  const categorias = useCatalogo("categorias");
  const cores = useCatalogo("cores");
  const estampas = useCatalogo("estampas");
  const tecidos = useCatalogo("tecidos");
  const mangas = useCatalogo("comprimentos-manga");
  const etiquetas = useEtiquetas();
  const criarEtiqueta = useCriarEtiqueta();
  const salvar = useSalvarPeca();
  const enviarFoto = useEnviarFoto();
  const iaAtiva = useFotoIaAtiva();
  const melhorarIa = useMelhorarFotoIa();

  const { control, handleSubmit, setValue, register, reset, formState } = useForm<Valores>({
    resolver: zodResolver(esquema) as Resolver<Valores>,
    defaultValues: peca ? valoresDe(peca) : VAZIO,
  });
  const v = useWatch({ control }) as Partial<Valores>;
  const set = <K extends keyof Valores>(k: K, valor: Valores[K] | undefined) =>
    // cast: o RHF nao aceita undefined em campo obrigatorio, mas limpar uma escolha e valido aqui
    setValue(k, valor as never, { shouldValidate: formState.isSubmitted, shouldDirty: true });

  const [preview, setPreview] = useState<string | null>(peca?.fotoUrl ?? null);
  const [foto, setFoto] = useState<Blob | null>(null);
  // as duas versões da foto nova: a padronizada (recortada, 4:5, fundo branco) e a original (quadrada); null = não deu para recortar
  const [versoes, setVersoes] = useState<{ original: Blob; padrao: Blob | null; ia: Blob | null; arquivo: File } | null>(null);
  const [versaoAtual, setVersaoAtual] = useState<"padrao" | "original" | "ia">("original");
  const [mostrandoPadrao, setMostrandoPadrao] = useState(false);
  // se a peca ja foi salva mas a foto falhou, tentar de novo atualiza a mesma peca em vez de duplicar
  const [salvaId, setSalvaId] = useState<number | null>(null);
  const [processando, setProcessando] = useState(false);
  const [corSugerida, setCorSugerida] = useState<string | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [aviso, setAviso] = useState<string | null>(null);
  const [novaEtiqueta, setNovaEtiqueta] = useState("");
  const camera = useRef<HTMLInputElement>(null);
  const galeria = useRef<HTMLInputElement>(null);

  const categoriaEscolhida = categorias.data?.find((c) => c.id === v.categoriaId);
  const slotEfetivo: Slot | undefined = v.slot ?? categoriaEscolhida?.slotPadrao;

  const mangaNaoSeEnquadra = mangas.data?.find((m) => semAcento(m.nome) === "nao se enquadra");

  /** Ao mudar a posição da peça, ajusta manga e "pode ser usada sozinha" para o que faz sentido nela. */
  function aplicarPadroesDoSlot(slot: Slot | undefined) {
    if (!slot) return;
    const semManga = SLOTS_SEM_MANGA_NEM_SOZINHA.includes(slot);
    if (mangaNaoSeEnquadra) {
      if (semManga) set("comprimentoMangaId", mangaNaoSeEnquadra.id);
      else if (v.comprimentoMangaId === mangaNaoSeEnquadra.id) set("comprimentoMangaId", undefined);
    }
    set("sozinhaNaoSeAplica", semManga);
    if (semManga) set("vesteSozinha", true);
  }

  function escolherVersao(blob: Blob, qual: "padrao" | "original" | "ia") {
    setFoto(blob);
    setVersaoAtual(qual);
    setMostrandoPadrao(qual !== "original");
    setPreview((antigo) => {
      if (antigo?.startsWith("blob:")) URL.revokeObjectURL(antigo);
      return URL.createObjectURL(blob);
    });
  }

  async function melhorar() {
    if (!versoes) return;
    setErro(null);
    try {
      const gerada = await melhorarIa.mutateAsync(await reduzirFoto(versoes.arquivo));
      const final = await finalizarFotoIa(gerada);
      setVersoes({ ...versoes, ia: final });
      escolherVersao(final, "ia");
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  async function aoEscolherFoto(arquivo: File | undefined) {
    if (!arquivo) return;
    setErro(null);
    setProcessando(true);
    try {
      const pronta = await prepararFoto(arquivo);
      let padrao: Blob | null = null;
      try {
        padrao = await padronizarFoto(arquivo);
      } catch {
        padrao = null; // se o recorte falhar por qualquer motivo, a foto original segue valendo
      }
      setVersoes({ original: pronta, padrao, ia: null, arquivo: arquivo });
      escolherVersao(padrao ?? pronta, padrao ? "padrao" : "original");
      const rgb = await corDominante(pronta);
      const paleta = cores.data ?? [];
      const sugerida = rgb ? corMaisProxima(rgb, paleta) : null;
      if (sugerida) {
        set("corPrimariaId", sugerida.id);
        setCorSugerida(sugerida.nome);
      } else {
        setCorSugerida(null);
      }
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setProcessando(false);
    }
  }

  async function adicionarEtiqueta() {
    const nome = novaEtiqueta.trim();
    if (!nome) return;
    try {
      const e = await criarEtiqueta.mutateAsync(nome);
      const atuais = v.etiquetaIds ?? [];
      if (!atuais.includes(e.id)) set("etiquetaIds", [...atuais, e.id]);
      setNovaEtiqueta("");
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  function corpoDe(d: Valores): PecaCorpo {
    return {
      categoriaId: d.categoriaId,
      slot: d.slot ?? categoriaEscolhida?.slotPadrao,
      nome: d.nome?.trim() || undefined,
      corPrimariaId: d.corPrimariaId ?? null,
      corSecundariaId: d.corSecundariaId ?? null,
      estampaId: d.estampaId ?? null,
      tecidoId: d.tecidoId ?? null,
      comprimentoMangaId: d.comprimentoMangaId ?? null,
      formalidade: d.formalidade ?? null,
      faixaTermica: d.faixaTermica ?? null,
      comprimentoPeca: d.comprimentoPeca?.trim() || undefined,
      marca: d.marca?.trim() || undefined,
      vesteSozinha: d.vesteSozinha,
      sozinhaNaoSeAplica: d.sozinhaNaoSeAplica,
      // a foto nova sobe por POST /pecas/{id}/foto logo apos salvar; aqui so se mantem a atual
      fotoUrl: peca?.fotoUrl ?? undefined,
      etiquetaIds: d.etiquetaIds,
    };
  }

  const enviar = (outra: boolean) =>
    handleSubmit(async (dados) => {
      setErro(null);
      setAviso(null);
      try {
        const salva = await salvar.mutateAsync({ id: peca?.id ?? salvaId ?? undefined, corpo: corpoDe(dados) });
        if (foto) {
          setSalvaId(salva.id);
          try {
            await enviarFoto.mutateAsync({ id: salva.id, foto });
          } catch (e) {
            setErro(`A peça foi salva, mas a foto não subiu: ${mensagemDeErro(e)} Toque em salvar para tentar de novo.`);
            return;
          }
        }
        setSalvaId(null);
        setFoto(null);
        if (outra) {
          reset(VAZIO);
          setPreview(null);
          setCorSugerida(null);
          setAviso("Peça salva. Pode cadastrar a próxima.");
          window.scrollTo({ top: 0, behavior: "smooth" });
        } else {
          router.push(editando ? `/pecas/${peca!.id}` : "/pecas");
        }
      } catch (e) {
        setErro(mensagemDeErro(e));
      }
    });

  const corPrimaria = cores.data?.find((c) => c.id === v.corPrimariaId);

  return (
    <form onSubmit={enviar(false)} className="flex flex-col gap-4 px-5 py-2" noValidate>
      {aviso && (
        <p role="status" className="rounded-2xl bg-green-50 dark:bg-green-950/50 px-4 py-3 text-sm text-green-800 dark:text-green-200">
          {aviso}
        </p>
      )}

        <section aria-label="Foto" className="vidro flex flex-col gap-3 rounded-3xl bg-cartao p-2 pb-4">
          <div className={`flex w-full items-center justify-center overflow-hidden rounded-[1.25rem] bg-creme ${mostrandoPadrao ? "aspect-[4/5]" : "aspect-square"}`}>
            {preview ? (
              // eslint-disable-next-line @next/next/no-img-element
              <img src={preview} alt="Prévia da peça" className="h-full w-full object-cover" />
            ) : (
              <p className="px-6 text-center text-sm text-tinta/60">
                {processando ? "Preparando a foto…" : "Peça esticada, fundo liso e luz de janela deixam a foto mais bonita."}
              </p>
            )}
          </div>
          {versoes && (versoes.padrao || versoes.ia) && (
            <div className="flex flex-wrap gap-2 px-3" role="group" aria-label="Versão da foto">
              {versoes.padrao && (
                <Chip ativo={versaoAtual === "padrao"} onClick={() => escolherVersao(versoes.padrao!, "padrao")}>
                  Padronizada
                </Chip>
              )}
              {versoes.ia && (
                <Chip ativo={versaoAtual === "ia"} onClick={() => escolherVersao(versoes.ia!, "ia")}>
                  IA
                </Chip>
              )}
              <Chip ativo={versaoAtual === "original"} onClick={() => escolherVersao(versoes.original, "original")}>
                Original
              </Chip>
            </div>
          )}
          {versoes && iaAtiva.data?.ativo && (
            <div className="flex flex-col gap-1 px-3">
              <Botao variante="secundario" onClick={melhorar} disabled={processando || melhorarIa.isPending}>
                {melhorarIa.isPending ? "A IA está arrumando a foto…" : versoes.ia ? "Refazer com IA" : "Melhorar com IA"}
              </Botao>
              <p className="px-2 text-xs text-tinta/55">Usa o Gemini (Google): esta foto é enviada ao Google. Pode levar até meio minuto.</p>
            </div>
          )}
          {versoes && !versoes.padrao && (
            <p className="px-5 text-xs text-tinta/60">
              Não consegui separar a peça do fundo (peça da cor do fundo ou fundo cheio de coisas). Usei a foto original.
            </p>
          )}
          <div className="flex gap-2 px-3">
            <Botao className="flex-1" onClick={() => camera.current?.click()} disabled={processando}>
              <IconeCamera width={20} height={20} />
              Tirar foto
            </Botao>
            <Botao variante="secundario" className="flex-1" onClick={() => galeria.current?.click()} disabled={processando}>
              <IconeImagem width={20} height={20} />
              Galeria
            </Botao>
          </div>
          <input
            ref={camera}
            type="file"
            accept="image/*"
            capture="environment"
            hidden
            onChange={(e) => {
              aoEscolherFoto(e.target.files?.[0]);
              e.target.value = "";
            }}
          />
          <input
            ref={galeria}
            type="file"
            accept="image/*"
            hidden
            onChange={(e) => {
              aoEscolherFoto(e.target.files?.[0]);
              e.target.value = "";
            }}
          />
          <p className="px-5 text-xs text-tinta/55">
            A peça é recortada do fundo, centralizada em uma moldura 4:5 branca com sombra e reduzida para até 300 KB no seu celular antes de subir. Peça esticada em fundo liso fica melhor.
          </p>
        </section>

      <section aria-label="Categoria" className="vidro flex flex-col gap-3 rounded-3xl bg-cartao p-5">
        <h2 className="text-base font-medium">Categoria</h2>
        {categorias.isPending ? (
          <Carregando tipo="chips" texto="Carregando categorias…" />
        ) : (
          <Escolha
            opcoes={categorias.data ?? []}
            valor={v.categoriaId}
            onChange={(id) => {
              set("categoriaId", id);
              set("slot", undefined);
              aplicarPadroesDoSlot(categorias.data?.find((c) => c.id === id)?.slotPadrao);
            }}
          />
        )}
        {formState.errors.categoriaId && <Erro mensagem={formState.errors.categoriaId.message ?? "Escolha a categoria"} />}
        {slotEfetivo && <p className="text-xs text-tinta/60">Posição no look: {SLOT_ROTULO[slotEfetivo]}</p>}
      </section>

      <section aria-label="Cor" className="vidro flex flex-col gap-3 rounded-3xl bg-cartao p-5">
        <h2 className="text-base font-medium">Cor principal</h2>
        {corSugerida && (
          <p className="text-xs text-tinta/60">Sugerida pela foto: {corSugerida}. Toque em outra para corrigir.</p>
        )}
        <Escolha opcoes={cores.data ?? []} valor={v.corPrimariaId} onChange={(id) => set("corPrimariaId", id)} cor />
      </section>

      <details className="vidro rounded-3xl bg-cartao p-5">
        <summary className="flex h-10 cursor-pointer items-center text-base font-medium">Mais detalhes (opcional)</summary>
        <div className="mt-4 flex flex-col gap-5">
          <Campo rotulo="Nome">
            <input {...register("nome")} className={CLASSE_INPUT} placeholder="Ex.: Blusa de seda branca" />
          </Campo>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Posição no look</h3>
            <div className="flex flex-wrap gap-2">
              {SLOTS.map((s) => (
                <Chip
                  key={s}
                  ativo={slotEfetivo === s}
                  onClick={() => {
                    set("slot", s);
                    aplicarPadroesDoSlot(s);
                  }}
                >
                  {SLOT_ROTULO[s]}
                </Chip>
              ))}
            </div>
          </div>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Formalidade (1 pijama, 3 casual arrumado, 5 cerimônia)</h3>
            <Nivel valor={v.formalidade} onChange={(n) => set("formalidade", n)} />
          </div>
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Faixa térmica (1 bem ventilada, 5 agasalho pesado)</h3>
            <Nivel valor={v.faixaTermica} onChange={(n) => set("faixaTermica", n)} />
          </div>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Cor secundária</h3>
            <Escolha opcoes={cores.data ?? []} valor={v.corSecundariaId} onChange={(id) => set("corSecundariaId", id)} cor />
          </div>
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Estampa</h3>
            <Escolha opcoes={estampas.data ?? []} valor={v.estampaId} onChange={(id) => set("estampaId", id)} />
          </div>
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Tecido</h3>
            <Escolha opcoes={tecidos.data ?? []} valor={v.tecidoId} onChange={(id) => set("tecidoId", id)} />
          </div>
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Comprimento da manga</h3>
            <Escolha opcoes={mangas.data ?? []} valor={v.comprimentoMangaId} onChange={(id) => set("comprimentoMangaId", id)} />
            {slotEfetivo && SLOTS_SEM_MANGA_NEM_SOZINHA.includes(slotEfetivo) && (
              <p className="text-xs text-tinta/60">Esta peça não tem manga: ficou como “Não se enquadra”.</p>
            )}
          </div>

          <Campo rotulo="Comprimento da peça">
            <input {...register("comprimentoPeca")} className={CLASSE_INPUT} placeholder="Ex.: midi" />
          </Campo>
          <Campo rotulo="Marca">
            <input {...register("marca")} className={CLASSE_INPUT} />
          </Campo>

          <div className="flex flex-col gap-1 rounded-2xl bg-creme px-4 py-2">
            <label className={`flex min-h-12 items-center gap-3 ${v.sozinhaNaoSeAplica ? "opacity-45" : ""}`}>
              <input
                type="checkbox"
                checked={!!v.vesteSozinha}
                disabled={!!v.sozinhaNaoSeAplica}
                onChange={(e) => set("vesteSozinha", e.target.checked)}
                className="h-6 w-6 shrink-0 accent-vinho"
              />
              <span className="text-base">Pode ser usada sozinha (desmarque para regata, que pede terceira peça)</span>
            </label>
            <label className="flex min-h-12 items-center gap-3">
              <input
                type="checkbox"
                checked={!!v.sozinhaNaoSeAplica}
                onChange={(e) => {
                  set("sozinhaNaoSeAplica", e.target.checked);
                  if (e.target.checked) set("vesteSozinha", true);
                }}
                className="h-6 w-6 shrink-0 accent-vinho"
              />
              <span className="text-base">Não se aplica (calça, saia, calçado, bolsa, acessório)</span>
            </label>
          </div>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-tinta/70">Etiquetas</h3>
            <div className="flex flex-wrap gap-2">
              {etiquetas.data?.map((e) => {
                const ativa = !!v.etiquetaIds?.includes(e.id);
                return (
                  <Chip
                    key={e.id}
                    ativo={ativa}
                    onClick={() =>
                      set(
                        "etiquetaIds",
                        ativa ? (v.etiquetaIds ?? []).filter((x) => x !== e.id) : [...(v.etiquetaIds ?? []), e.id],
                      )
                    }
                  >
                    {e.nome}
                  </Chip>
                );
              })}
            </div>
            <div className="flex gap-2">
              <input
                value={novaEtiqueta}
                onChange={(e) => setNovaEtiqueta(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === "Enter") {
                    e.preventDefault();
                    adicionarEtiqueta();
                  }
                }}
                placeholder="Nova etiqueta (ex.: queridinha)"
                className={CLASSE_INPUT}
              />
              <Botao variante="secundario" onClick={adicionarEtiqueta}>
                Criar
              </Botao>
            </div>
          </div>
        </div>
      </details>

      {erro && <Erro mensagem={erro} />}

      {corPrimaria && !editando && (
        <p className="text-xs text-tinta/60">Cor escolhida: {corPrimaria.nome}</p>
      )}

      <div className="sticky bottom-(--barra) after:absolute after:inset-x-0 after:top-full after:h-(--barra) after:bg-creme -mx-5 flex gap-2 bg-creme/95 px-5 pb-3 pt-3 backdrop-blur">
        <Botao type="submit" className="flex-1" disabled={salvar.isPending || enviarFoto.isPending || processando}>
          {salvar.isPending ? "Salvando…" : "Salvar"}
        </Botao>
        {!editando && (
          <Botao
            variante="secundario"
            className="flex-1"
            disabled={salvar.isPending || enviarFoto.isPending || processando}
            onClick={enviar(true)}
          >
            Salvar e outra
          </Botao>
        )}
      </div>
    </form>
  );
}
