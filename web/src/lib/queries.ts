"use client";

import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "./api";
import type {
  PreferenciaCor,
  PreferenciaCorpo,
  Preferencias,
  AgendaDia,
  CatalogoCorpo,
  Conta,
  Estatistica,
  Look,
  LookCorpo,
  Veredito,
  VereditoPar,
  Etiqueta,
  FiltroPecas,
  ItemCatalogo,
  Ocasiao,
  OcasiaoCorpo,
  Sugestao,
  SugestaoCorpo,
  Pagina,
  Peca,
  PecaCorpo,
  RotaCatalogo,
  Slot,
} from "./types";

const TAMANHO_PAGINA = 20;

// ---------- catalogos ----------
export function useCatalogo(rota: RotaCatalogo, incluirInativos = false) {
  return useQuery({
    queryKey: ["catalogo", rota, incluirInativos],
    queryFn: () =>
      api<ItemCatalogo[]>(`/catalogos/${rota}`, { params: { incluirInativos: incluirInativos || undefined } }),
    // o banco ordena sem acento ("Óculos" ia para o fim); mangas ja vem na ordem dela
    select: (itens) =>
      rota === "comprimentos-manga" ? itens : [...itens].sort((a, b) => a.nome.localeCompare(b.nome, "pt-BR")),
  });
}

export function useSalvarCatalogo(rota: RotaCatalogo) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, corpo }: { id?: number; corpo: CatalogoCorpo }) =>
      id
        ? api<ItemCatalogo>(`/catalogos/${rota}/${id}`, { metodo: "PUT", corpo })
        : api<ItemCatalogo>(`/catalogos/${rota}`, { metodo: "POST", corpo }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["catalogo", rota] }),
  });
}

export function useAtivarCatalogo(rota: RotaCatalogo) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ativo }: { id: number; ativo: boolean }) =>
      api<ItemCatalogo>(`/catalogos/${rota}/${id}/ativo`, { metodo: "PATCH", corpo: { ativo } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["catalogo", rota] }),
  });
}

// ---------- etiquetas ----------
export function useEtiquetas() {
  return useQuery({ queryKey: ["etiquetas"], queryFn: () => api<Etiqueta[]>("/etiquetas") });
}

export function useCriarEtiqueta() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (nome: string) => api<Etiqueta>("/etiquetas", { metodo: "POST", corpo: { nome } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["etiquetas"] }),
  });
}

// ---------- ocasioes ----------
export function useOcasioes(incluirInativas = false) {
  return useQuery({
    queryKey: ["ocasioes", incluirInativas],
    queryFn: () => api<Ocasiao[]>("/ocasioes", { params: { incluirInativas: incluirInativas || undefined } }),
  });
}

export function useSalvarOcasiao() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, corpo }: { id?: number; corpo: OcasiaoCorpo }) =>
      id
        ? api<Ocasiao>(`/ocasioes/${id}`, { metodo: "PUT", corpo })
        : api<Ocasiao>("/ocasioes", { metodo: "POST", corpo }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["ocasioes"] }),
  });
}

export function useExcluirCatalogo(rota: RotaCatalogo) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/catalogos/${rota}/${id}`, { metodo: "DELETE" }),
    // apagar cor ou categoria tambem leva gostos e proibicoes, entao recarrega o que depende delas
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["catalogo", rota] });
      qc.invalidateQueries({ queryKey: ["ocasioes"] });
      qc.invalidateQueries({ queryKey: ["preferencias"] });
    },
  });
}

export function useExcluirOcasiao() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/ocasioes/${id}`, { metodo: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["ocasioes"] }),
  });
}

// ---------- conta ----------
export function useConta(habilitada = true) {
  return useQuery({ queryKey: ["conta"], queryFn: () => api<Conta>("/conta"), enabled: habilitada, staleTime: 60_000 });
}

export function useRenomearConta() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (nome: string) => api<Conta>("/conta", { metodo: "PUT", corpo: { nome } }),
    onSuccess: (c) => qc.setQueryData(["conta"], c),
  });
}

export function useTrocarSenha() {
  return useMutation({
    mutationFn: (corpo: { senhaAtual?: string; novaSenha: string }) =>
      api<void>("/conta/senha", { metodo: "PUT", corpo }),
  });
}

export function useFotoDaConta() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (foto: Blob | null) => {
      if (foto === null) return api<Conta>("/conta/foto", { metodo: "DELETE" });
      const form = new FormData();
      form.append("arquivo", foto, "perfil.jpg");
      return api<Conta>("/conta/foto", { metodo: "POST", corpo: form });
    },
    onSuccess: (c) => qc.setQueryData(["conta"], c),
  });
}

export function useAtivarOcasiao() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ativo }: { id: number; ativo: boolean }) =>
      api<Ocasiao>(`/ocasioes/${id}/ativo`, { metodo: "PATCH", corpo: { ativo } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["ocasioes"] }),
  });
}

// ---------- pecas ----------
export function usePecas(filtro: FiltroPecas) {
  return useInfiniteQuery({
    queryKey: ["pecas", filtro],
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      api<Pagina<Peca>>("/pecas", { params: { ...filtro, page: pageParam, size: TAMANHO_PAGINA } }),
    getNextPageParam: (ultima) => (ultima.pagina + 1 < ultima.totalPaginas ? ultima.pagina + 1 : undefined),
  });
}

export function usePeca(id: number) {
  return useQuery({ queryKey: ["peca", id], queryFn: () => api<Peca>(`/pecas/${id}`) });
}

export function useSalvarPeca() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, corpo }: { id?: number; corpo: PecaCorpo }) =>
      id
        ? api<Peca>(`/pecas/${id}`, { metodo: "PUT", corpo })
        : api<Peca>("/pecas", { metodo: "POST", corpo }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pecas"] });
      qc.invalidateQueries({ queryKey: ["peca"] });
    },
  });
}

/** Envia a foto ja recortada e comprimida (JPEG de ate 300 KB) para o servidor guardar no bucket. */
/** O botão "Melhorar com IA" só existe se o servidor tiver a chave do Gemini. */
export function useFotoIaAtiva() {
  return useQuery({
    queryKey: ["ia-foto-config"],
    queryFn: () => api<{ ativo: boolean }>("/ia/foto/config"),
    staleTime: 10 * 60_000,
    retry: false,
  });
}

/** Manda a foto ao servidor, que pede ao Gemini a versão de catálogo. Devolve a imagem pronta. */
export function useMelhorarFotoIa() {
  return useMutation({
    mutationFn: async (foto: Blob) => {
      const form = new FormData();
      form.append("arquivo", foto, "peca.jpg");
      const r = await api<{ imagem: string; tipo: string }>("/ia/foto/melhorar", { metodo: "POST", corpo: form });
      const bytes = Uint8Array.from(atob(r.imagem), (c) => c.charCodeAt(0));
      return new Blob([bytes], { type: r.tipo });
    },
  });
}

export function useEnviarFoto() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, foto }: { id: number; foto: Blob }) => {
      const form = new FormData();
      form.append("arquivo", foto, "peca.jpg");
      return api<Peca>(`/pecas/${id}/foto`, { metodo: "POST", corpo: form });
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pecas"] });
      qc.invalidateQueries({ queryKey: ["peca"] });
      qc.invalidateQueries({ queryKey: ["pecas-slot"] });
      qc.invalidateQueries({ queryKey: ["looks"] });
      qc.invalidateQueries({ queryKey: ["look"] });
      qc.invalidateQueries({ queryKey: ["agenda"] });
    },
  });
}

export function useDisponibilidade() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, disponivel }: { id: number; disponivel: boolean }) =>
      api<Peca>(`/pecas/${id}/disponibilidade`, { metodo: "PATCH", corpo: { disponivel } }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pecas"] });
      qc.invalidateQueries({ queryKey: ["peca"] });
      qc.invalidateQueries({ queryKey: ["looks"] });
      qc.invalidateQueries({ queryKey: ["agenda"] });
      qc.invalidateQueries({ queryKey: ["estatisticas"] });
    },
  });
}

export function useExcluirPeca() {
  const qc = useQueryClient();
  return useMutation({
    // Peca em looks salvos so sai com confirmar=true; o servidor marca esses looks como incompletos (RN-26).
    mutationFn: ({ id, confirmar }: { id: number; confirmar?: boolean }) =>
      api<void>(`/pecas/${id}`, { metodo: "DELETE", params: { confirmar: confirmar || undefined } }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pecas"] });
      qc.invalidateQueries({ queryKey: ["peca"] });
      qc.invalidateQueries({ queryKey: ["looks"] });
      qc.invalidateQueries({ queryKey: ["agenda"] });
      qc.invalidateQueries({ queryKey: ["estatisticas"] });
      qc.invalidateQueries({ queryKey: ["vereditos"] });
    },
  });
}

/** Pecas de uma posicao, para os carrosseis da tela Montar (ate 100, as mais novas primeiro). */
export function usePecasDoSlot(slot: Slot) {
  return useQuery({
    queryKey: ["pecas-slot", slot],
    queryFn: () => api<Pagina<Peca>>("/pecas", { params: { slot, size: 100 } }),
    select: (p) => p.itens,
  });
}

/** Qualquer mudanca de look mexe em pecas (uso), agenda e estatisticas. */
function invalidarLooks(qc: ReturnType<typeof useQueryClient>) {
  for (const k of ["looks", "look", "agenda", "pecas", "peca", "pecas-slot", "estatisticas"]) {
    qc.invalidateQueries({ queryKey: [k] });
  }
}

// ---------- looks ----------
export function useLooks(favoritos = false) {
  return useQuery({
    queryKey: ["looks", favoritos],
    queryFn: () => api<Look[]>("/looks", { params: { favoritos: favoritos || undefined } }),
  });
}

export function useLook(id: number | null) {
  return useQuery({
    queryKey: ["look", id],
    queryFn: () => api<Look>(`/looks/${id}`),
    enabled: id !== null && !Number.isNaN(id),
  });
}

export function useSalvarLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, corpo }: { id?: number; corpo: LookCorpo }) =>
      id ? api<Look>(`/looks/${id}`, { metodo: "PUT", corpo }) : api<Look>("/looks", { metodo: "POST", corpo }),
    onSuccess: () => invalidarLooks(qc),
  });
}

export function useSugerir() {
  return useMutation({
    mutationFn: (corpo: SugestaoCorpo) => api<Sugestao>("/sugestoes", { metodo: "POST", corpo }),
  });
}

/** RN-22: "não gostei" de um look sugerido. Silencioso: a tela não espera resposta. */
export function useRecusarLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (pecaIds: number[]) => api<void>("/sugestoes/recusar", { metodo: "POST", corpo: { pecaIds } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["preferencias"] }),
  });
}

export function usePreferencias() {
  return useQuery({ queryKey: ["preferencias"], queryFn: () => api<Preferencias>("/preferencias/cores") });
}

export function useMarcarPreferencia() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (corpo: PreferenciaCorpo) => api<PreferenciaCor>("/preferencias/cores", { metodo: "POST", corpo }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["preferencias"] }),
  });
}

export function useRemoverPreferencia() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/preferencias/cores/${id}`, { metodo: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["preferencias"] }),
  });
}

export function useExcluirLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/looks/${id}`, { metodo: "DELETE" }),
    onSuccess: () => invalidarLooks(qc),
  });
}

export function useFavoritarLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, favorito }: { id: number; favorito: boolean }) =>
      api<Look>(`/looks/${id}/favorito`, { metodo: "PATCH", corpo: { favorito } }),
    onSuccess: () => invalidarLooks(qc),
  });
}

/** RN-07: usar marca todas as pecas de uma vez; liberar desfaz, tambem de uma vez (RN-06). */
export function useUsoDoLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, usar }: { id: number; usar: boolean }) =>
      api<Look>(`/looks/${id}/${usar ? "usar" : "liberar"}`, { metodo: "POST" }),
    onSuccess: () => invalidarLooks(qc),
  });
}

// ---------- agenda ----------
export function useAgenda() {
  return useQuery({ queryKey: ["agenda"], queryFn: () => api<AgendaDia[]>("/agenda") });
}

export function useAgendar() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ data, lookId }: { data: string; lookId: number }) =>
      api<AgendaDia>(`/agenda/${data}`, { metodo: "PUT", corpo: { lookId } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["agenda"] }),
  });
}

export function useRemoverDaAgenda() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (data: string) => api<void>(`/agenda/${data}`, { metodo: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["agenda"] }),
  });
}

// ---------- vereditos ----------
export function useVereditos(pecaId: number) {
  return useQuery({
    queryKey: ["vereditos", pecaId],
    queryFn: () => api<VereditoPar[]>("/vereditos", { params: { pecaId } }),
  });
}

export function useRegistrarVeredito() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (corpo: { pecaAId: number; pecaBId: number; veredito: Veredito }) =>
      api<VereditoPar>("/vereditos", { metodo: "POST", corpo }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["vereditos"] }),
  });
}

export function useRemoverVeredito() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/vereditos/${id}`, { metodo: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["vereditos"] }),
  });
}

// ---------- estatisticas ----------
export function useEstatisticas() {
  return useQuery({ queryKey: ["estatisticas"], queryFn: () => api<Estatistica>("/estatisticas") });
}
