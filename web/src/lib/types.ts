export type Slot =
  | "TOPO"
  | "BASE"
  | "PECA_UNICA"
  | "TERCEIRA_PECA"
  | "CALCADO"
  | "BOLSA"
  | "ACESSORIO";

export const SLOTS: Slot[] = ["TOPO", "BASE", "PECA_UNICA", "TERCEIRA_PECA", "CALCADO", "BOLSA", "ACESSORIO"];

export const SLOT_ROTULO: Record<Slot, string> = {
  TOPO: "Parte de cima",
  BASE: "Parte de baixo",
  PECA_UNICA: "Peça única",
  TERCEIRA_PECA: "Terceira peça",
  CALCADO: "Calçado",
  BOLSA: "Bolsa",
  ACESSORIO: "Acessório",
};

/** As cinco rotas de catalogo editaveis (valores sao dela; as rotas sao fixas). */
export type RotaCatalogo = "categorias" | "cores" | "estampas" | "tecidos" | "comprimentos-manga";

export interface ItemCatalogo {
  id: number;
  nome: string;
  ativo: boolean;
  slotPadrao?: Slot;
  hex?: string;
  neutra?: boolean;
  ordem?: number;
  calcadoAberto?: boolean;
}

export interface CatalogoCorpo {
  nome: string;
  slotPadrao?: Slot;
  hex?: string;
  neutra?: boolean;
  ordem?: number;
  calcadoAberto?: boolean;
}

export interface Etiqueta {
  id: number;
  nome: string;
}

export type AmbienteTermico = "FRIO" | "NEUTRO" | "QUENTE";

export const AMBIENTE_ROTULO: Record<AmbienteTermico, string> = {
  FRIO: "Frio",
  NEUTRO: "Neutro",
  QUENTE: "Quente",
};

export interface Ocasiao {
  id: number;
  nome: string;
  formalidadeMinima: number;
  exigeCalcadoFechado: boolean;
  ambienteTermico: AmbienteTermico;
  ativo: boolean;
  categoriasProibidasIds: number[];
}

export interface OcasiaoCorpo {
  nome: string;
  formalidadeMinima: number;
  exigeCalcadoFechado: boolean;
  ambienteTermico: AmbienteTermico;
  categoriasProibidasIds: number[];
}

export interface Peca {
  id: number;
  nome: string | null;
  slot: Slot;
  categoriaId: number | null;
  formalidade: number | null;
  faixaTermica: number | null;
  corPrimariaId: number | null;
  corSecundariaId: number | null;
  estampaId: number | null;
  tecidoId: number | null;
  comprimentoMangaId: number | null;
  comprimentoPeca: string | null;
  marca: string | null;
  vesteSozinha: boolean;
  sozinhaNaoSeAplica: boolean;
  fotoUrl: string | null;
  disponivel: boolean;
  vezesUsada: number;
  ultimoUso: string | null;
  etiquetaIds: number[];
  criadaEm: string;
}

export interface PecaCorpo {
  nome?: string;
  categoriaId: number;
  slot?: Slot;
  formalidade?: number | null;
  faixaTermica?: number | null;
  corPrimariaId?: number | null;
  corSecundariaId?: number | null;
  estampaId?: number | null;
  tecidoId?: number | null;
  comprimentoMangaId?: number | null;
  comprimentoPeca?: string;
  marca?: string;
  vesteSozinha?: boolean;
  sozinhaNaoSeAplica?: boolean;
  fotoUrl?: string;
  etiquetaIds?: number[];
}

export interface Pagina<T> {
  itens: T[];
  pagina: number;
  tamanho: number;
  total: number;
  totalPaginas: number;
}

/** Filtros da grade (RF-14). Todos opcionais e acumulaveis. */
export interface FiltroPecas {
  categoria?: number;
  slot?: Slot;
  formalidadeMin?: number;
  formalidadeMax?: number;
  faixaTermica?: number;
  corPrimaria?: number;
  estampa?: number;
  tecido?: number;
  comprimentoManga?: number;
  etiquetas?: number[];
  disponivel?: boolean;
  busca?: string;
}

// ---------- Fase 2: looks, agenda, vereditos, estatisticas ----------

/** Dados minimos da peca para desenhar um look. */
export interface PecaResumo {
  id: number;
  nome: string | null;
  slot: Slot;
  categoriaId: number | null;
  corPrimariaId: number | null;
  fotoUrl: string | null;
  disponivel: boolean;
}

export interface Look {
  id: number;
  nome: string | null;
  favorito: boolean;
  incompleto: boolean;
  ocasiaoIds: number[];
  itens: PecaResumo[];
  criadoEm: string;
}

export interface LookCorpo {
  nome?: string;
  ocasiaoIds: number[];
  pecaIds: number[];
}

export interface AgendaDia {
  data: string; // yyyy-MM-dd
  ocasiaoIds: number[];
  look: Look | null;
}

export type Veredito = "COMBINA" | "NAO_COMBINA";

export interface VereditoPar {
  id: number;
  pecaA: PecaResumo;
  pecaB: PecaResumo;
  veredito: Veredito;
}

export interface ItemEstatistica {
  id: number;
  nome: string | null;
  categoriaId: number | null;
  slot: Slot;
  corPrimariaId: number | null;
  fotoUrl: string | null;
  vezesUsada: number;
  ultimoUso: string | null;
  nuncaUsada: boolean;
}

export interface Estatistica {
  totalPecas: number;
  nuncaUsadas: number;
  totalUsos: number;
  itens: ItemEstatistica[];
}

// ---------- Fase 3: sugestao por regras ----------

export interface SugestaoCorpo {
  ocasiaoIds: number[];
  pecaFixaIds?: number[];
  excluirCategoriaIds?: number[];
  exigirTerceiraPeca?: boolean;
  incluirAcessorios?: boolean;
  temperaturaMaximaC?: number;
  temperaturaMinimaC?: number;
}

export interface LookProposto {
  itens: PecaResumo[];
  pontuacao: number;
  motivos: string[];
  alertas: string[];
  formalidade: number | null;
  faixaSemTerceira: number | null;
  faixaComTerceira: number | null;
  comTerceiraPeca: boolean;
}

export interface Sugestao {
  looks: LookProposto[];
  avisos: string[];
  /** Explica o efeito da previsão do dia; nulo quando ela não foi enviada. */
  clima: string | null;
}

export type OrigemPreferencia = "MANUAL" | "APRENDIDA";

export interface PreferenciaCor {
  id: number;
  corAId: number;
  corBId: number;
  veredito: Veredito;
  peso: number;
  origem: OrigemPreferencia;
}

/** Par de cores que o app está contando, mas que ainda não virou preferência. */
export interface ObservacaoCor {
  corAId: number;
  corBId: number;
  peso: number;
}

export interface Preferencias {
  preferencias: PreferenciaCor[];
  emObservacao: ObservacaoCor[];
}

export interface PreferenciaCorpo {
  corAId: number;
  corBId: number;
  veredito: Veredito;
}

export interface Conta {
  id: number;
  nome: string;
  email: string;
  fotoUrl: string | null;
  /** falso = conta criada pelo Google que ainda não definiu uma senha */
  temSenha: boolean;
  google: boolean;
}
