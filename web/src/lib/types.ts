export type Slot =
  | "TOPO"
  | "BASE"
  | "PECA_UNICA"
  | "TERCEIRA_PECA"
  | "CALCADO"
  | "BOLSA"
  | "ACESSORIO";

export const SLOTS: Slot[] = ["TOPO", "BASE", "PECA_UNICA", "TERCEIRA_PECA", "CALCADO", "BOLSA", "ACESSORIO"];

export const SLOT_LABEL: Record<Slot, string> = {
  TOPO: "Parte de cima",
  BASE: "Parte de baixo",
  PECA_UNICA: "Peça única",
  TERCEIRA_PECA: "Terceira peça",
  CALCADO: "Calçado",
  BOLSA: "Bolsa",
  ACESSORIO: "Acessório",
};

/** The five editable catalog routes (the values are the user's; the routes are fixed). */
export type CatalogRoute = "categories" | "colors" | "patterns" | "fabrics" | "sleeve-lengths";

export interface CatalogItem {
  id: number;
  name: string;
  active: boolean;
  defaultSlot?: Slot;
  hex?: string;
  neutral?: boolean;
  order?: number;
  openFootwear?: boolean;
}

export interface CatalogBody {
  name: string;
  defaultSlot?: Slot;
  hex?: string;
  neutral?: boolean;
  order?: number;
  openFootwear?: boolean;
}

export interface Tag {
  id: number;
  name: string;
}

export type ThermalEnvironment = "FRIO" | "NEUTRO" | "QUENTE";

export const ENVIRONMENT_LABEL: Record<ThermalEnvironment, string> = {
  FRIO: "Frio",
  NEUTRO: "Neutro",
  QUENTE: "Quente",
};

export interface Occasion {
  id: number;
  name: string;
  minimumFormality: number;
  requiresClosedFootwear: boolean;
  thermalEnvironment: ThermalEnvironment;
  active: boolean;
  bannedCategoryIds: number[];
}

export interface OccasionBody {
  name: string;
  minimumFormality: number;
  requiresClosedFootwear: boolean;
  thermalEnvironment: ThermalEnvironment;
  bannedCategoryIds: number[];
}

export interface Piece {
  id: number;
  name: string | null;
  slot: Slot;
  categoryId: number | null;
  formality: number | null;
  thermalBand: number | null;
  primaryColorId: number | null;
  secondaryColorId: number | null;
  patternId: number | null;
  fabricId: number | null;
  secondaryFabricId: number | null;
  sleeveLengthId: number | null;
  pieceLength: string | null;
  brand: string | null;
  wornAlone: boolean;
  aloneNotApplicable: boolean;
  photoUrl: string | null;
  available: boolean;
  timesUsed: number;
  lastUse: string | null;
  tagIds: number[];
  createdAt: string;
}

export interface PieceBody {
  name?: string;
  categoryId: number;
  slot?: Slot;
  formality?: number | null;
  thermalBand?: number | null;
  primaryColorId?: number | null;
  secondaryColorId?: number | null;
  patternId?: number | null;
  fabricId?: number | null;
  secondaryFabricId?: number | null;
  sleeveLengthId?: number | null;
  pieceLength?: string;
  brand?: string;
  wornAlone?: boolean;
  aloneNotApplicable?: boolean;
  photoUrl?: string;
  tagIds?: number[];
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
}

/** Grid filters (RF-14). All optional and cumulative. */
export interface PieceFilters {
  category?: number;
  slot?: Slot;
  formalityMin?: number;
  formalityMax?: number;
  thermalBand?: number;
  primaryColor?: number;
  pattern?: number;
  fabric?: number;
  sleeveLength?: number;
  tags?: number[];
  available?: boolean;
  search?: string;
}

// ---------- Phase 2: looks, schedule, verdicts, stats ----------

/** Minimal piece data to draw a look. */
export interface PieceSummary {
  id: number;
  name: string | null;
  slot: Slot;
  categoryId: number | null;
  primaryColorId: number | null;
  photoUrl: string | null;
  available: boolean;
}

export interface Look {
  id: number;
  name: string | null;
  favorite: boolean;
  incomplete: boolean;
  occasionIds: number[];
  items: PieceSummary[];
  createdOn: string;
}

export interface LookBody {
  name?: string;
  occasionIds: number[];
  pieceIds: number[];
}

export interface ScheduleDay {
  date: string; // yyyy-MM-dd
  occasionIds: number[];
  look: Look | null;
}

export type Verdict = "COMBINA" | "NAO_COMBINA";

export interface PairVerdict {
  id: number;
  pieceA: PieceSummary;
  pieceB: PieceSummary;
  verdict: Verdict;
}

export interface StatsItem {
  id: number;
  name: string | null;
  categoryId: number | null;
  slot: Slot;
  primaryColorId: number | null;
  photoUrl: string | null;
  timesUsed: number;
  lastUse: string | null;
  neverUsed: boolean;
}

export interface Stats {
  totalPieces: number;
  neverUsedOnes: number;
  totalUses: number;
  items: StatsItem[];
}

// ---------- Phase 3: rule-based suggestion ----------

export interface SuggestionBody {
  occasionIds: number[];
  pinnedPieceIds?: number[];
  excludedCategoryIds?: number[];
  requireLayer?: boolean;
  includeAccessories?: boolean;
  maxTemperatureC?: number;
  minTemperatureC?: number;
}

export interface ProposedLook {
  items: PieceSummary[];
  score: number;
  reasons: string[];
  warnings: string[];
  formality: number | null;
  bandWithoutLayer: number | null;
  bandWithLayer: number | null;
  withLayer: boolean;
}

export interface Suggestion {
  looks: ProposedLook[];
  notices: string[];
  /** Explains the effect of the day's forecast; null when it was not sent. */
  weather: string | null;
}

export type PreferenceOrigin = "MANUAL" | "APRENDIDA";

export interface ColorPreference {
  id: number;
  colorAId: number;
  colorBId: number;
  verdict: Verdict;
  weight: number;
  origin: PreferenceOrigin;
}

/** Color pair the app is counting, but that has not become a preference yet. */
export interface ColorObservation {
  colorAId: number;
  colorBId: number;
  weight: number;
}

export interface PreferencesPage {
  preferences: ColorPreference[];
  underObservation: ColorObservation[];
}

export interface PreferenceBody {
  colorAId: number;
  colorBId: number;
  verdict: Verdict;
}

export interface Account {
  id: number;
  name: string;
  email: string;
  photoUrl: string | null;
  /** false = account created through Google that has not set a password yet */
  hasPassword: boolean;
  google: boolean;
}
