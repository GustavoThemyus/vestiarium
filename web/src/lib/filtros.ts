import type { FiltroPecas, Slot } from "./types";

/** Os filtros vivem na URL: ao refinar, os anteriores continuam la (RF-15), e o botao voltar funciona. */
export function filtroDeUrl(p: URLSearchParams): FiltroPecas {
  const num = (k: string) => {
    const v = p.get(k);
    return v && !Number.isNaN(Number(v)) ? Number(v) : undefined;
  };
  const etiquetas = p.getAll("etiquetas").map(Number).filter((n) => !Number.isNaN(n));
  return {
    categoria: num("categoria"),
    slot: (p.get("slot") as Slot | null) ?? undefined,
    formalidadeMin: num("formalidadeMin"),
    formalidadeMax: num("formalidadeMax"),
    faixaTermica: num("faixaTermica"),
    corPrimaria: num("corPrimaria"),
    estampa: num("estampa"),
    tecido: num("tecido"),
    comprimentoManga: num("comprimentoManga"),
    etiquetas: etiquetas.length ? etiquetas : undefined,
    disponivel: p.get("disponivel") === "1" ? true : undefined,
    busca: p.get("busca") ?? undefined,
  };
}

export function filtroParaQuery(f: FiltroPecas): string {
  const q = new URLSearchParams();
  for (const [k, v] of Object.entries(f)) {
    if (v === undefined || v === null || v === "") continue;
    if (Array.isArray(v)) v.forEach((x) => q.append(k, String(x)));
    else if (k === "disponivel") q.set(k, v ? "1" : "0");
    else q.set(k, String(v));
  }
  const s = q.toString();
  return s ? `?${s}` : "";
}
