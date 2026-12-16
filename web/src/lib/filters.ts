import type { PieceFilters, Slot } from "./types";

/** Os filtros vivem na URL: ao refinar, os anteriores continuam la (RF-15), e o botao voltar funciona. */
export function filterFromUrl(p: URLSearchParams): PieceFilters {
  const num = (k: string) => {
    const v = p.get(k);
    return v && !Number.isNaN(Number(v)) ? Number(v) : undefined;
  };
  const tags = p.getAll("tags").map(Number).filter((n) => !Number.isNaN(n));
  return {
    category: num("category"),
    slot: (p.get("slot") as Slot | null) ?? undefined,
    formalityMin: num("formalityMin"),
    formalityMax: num("formalityMax"),
    thermalBand: num("thermalBand"),
    primaryColor: num("primaryColor"),
    pattern: num("pattern"),
    fabric: num("fabric"),
    sleeveLength: num("sleeveLength"),
    tags: tags.length ? tags : undefined,
    available: p.get("available") === "1" ? true : undefined,
    search: p.get("search") ?? undefined,
  };
}

export function filterToQuery(f: PieceFilters): string {
  const q = new URLSearchParams();
  for (const [k, v] of Object.entries(f)) {
    if (v === undefined || v === null || v === "") continue;
    if (Array.isArray(v)) v.forEach((x) => q.append(k, String(x)));
    else if (k === "available") q.set(k, v ? "1" : "0");
    else q.set(k, String(v));
  }
  const s = q.toString();
  return s ? `?${s}` : "";
}
