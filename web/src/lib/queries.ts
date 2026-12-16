"use client";

import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "./api";
import type {
  ColorPreference,
  PreferenceBody,
  PreferencesPage,
  ScheduleDay,
  CatalogBody,
  Account,
  Stats,
  Look,
  LookBody,
  Verdict,
  PairVerdict,
  Tag,
  PieceFilters,
  CatalogItem,
  Occasion,
  OccasionBody,
  Suggestion,
  SuggestionBody,
  Page,
  Piece,
  PieceBody,
  CatalogRoute,
  Slot,
} from "./types";

const PAGE_SIZE = 20;

// ---------- catalogs ----------
export function useCatalog(route: CatalogRoute, includeInactiveOnes = false) {
  return useQuery({
    queryKey: ["catalog", route, includeInactiveOnes],
    queryFn: () =>
      api<CatalogItem[]>(`/catalogs/${route}`, { params: { includeInactiveOnes: includeInactiveOnes || undefined } }),
    // the database sorts ignoring no accents ("Óculos" went last); sleeves already come in their own order
    select: (items) =>
      route === "sleeve-lengths" ? items : [...items].sort((a, b) => a.name.localeCompare(b.name, "pt-BR")),
  });
}

export function useSaveCatalog(route: CatalogRoute) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }: { id?: number; body: CatalogBody }) =>
      id
        ? api<CatalogItem>(`/catalogs/${route}/${id}`, { method: "PUT", body })
        : api<CatalogItem>(`/catalogs/${route}`, { method: "POST", body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["catalog", route] }),
  });
}

export function useActivateCatalog(route: CatalogRoute) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      api<CatalogItem>(`/catalogs/${route}/${id}/active`, { method: "PATCH", body: { active } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["catalog", route] }),
  });
}

// ---------- tags ----------
export function useTags() {
  return useQuery({ queryKey: ["tags"], queryFn: () => api<Tag[]>("/tags") });
}

export function useCreateTag() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (name: string) => api<Tag>("/tags", { method: "POST", body: { name } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["tags"] }),
  });
}

// ---------- occasions ----------
export function useOccasions(includeInactive = false) {
  return useQuery({
    queryKey: ["occasions", includeInactive],
    queryFn: () => api<Occasion[]>("/occasions", { params: { includeInactive: includeInactive || undefined } }),
  });
}

export function useSaveOccasion() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }: { id?: number; body: OccasionBody }) =>
      id
        ? api<Occasion>(`/occasions/${id}`, { method: "PUT", body })
        : api<Occasion>("/occasions", { method: "POST", body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["occasions"] }),
  });
}

export function useDeleteCatalog(route: CatalogRoute) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/catalogs/${route}/${id}`, { method: "DELETE" }),
    // deleting a color or category also removes tastes and bans, so reload what depends on them
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["catalog", route] });
      qc.invalidateQueries({ queryKey: ["occasions"] });
      qc.invalidateQueries({ queryKey: ["preferences"] });
    },
  });
}

export function useDeleteOccasion() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/occasions/${id}`, { method: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["occasions"] }),
  });
}

// ---------- account ----------
export function useAccount(enabledFlag = true) {
  return useQuery({ queryKey: ["account"], queryFn: () => api<Account>("/account"), enabled: enabledFlag, staleTime: 60_000 });
}

export function useRenameAccount() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (name: string) => api<Account>("/account", { method: "PUT", body: { name } }),
    onSuccess: (c) => qc.setQueryData(["account"], c),
  });
}

export function useChangePassword() {
  return useMutation({
    mutationFn: (body: { currentPassword?: string; newPassword: string }) =>
      api<void>("/account/password", { method: "PUT", body }),
  });
}

export function useAccountPhoto() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (photo: Blob | null) => {
      if (photo === null) return api<Account>("/account/photo", { method: "DELETE" });
      const form = new FormData();
      form.append("file", photo, "perfil.jpg");
      return api<Account>("/account/photo", { method: "POST", body: form });
    },
    onSuccess: (c) => qc.setQueryData(["account"], c),
  });
}

export function useActivateOccasion() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      api<Occasion>(`/occasions/${id}/active`, { method: "PATCH", body: { active } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["occasions"] }),
  });
}

// ---------- pieces ----------
export function usePieces(filter: PieceFilters) {
  return useInfiniteQuery({
    queryKey: ["pieces", filter],
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      api<Page<Piece>>("/pieces", { params: { ...filter, page: pageParam, size: PAGE_SIZE } }),
    getNextPageParam: (lastOne) => (lastOne.page + 1 < lastOne.totalPages ? lastOne.page + 1 : undefined),
  });
}

export function usePiece(id: number) {
  return useQuery({ queryKey: ["piece", id], queryFn: () => api<Piece>(`/pieces/${id}`) });
}

export function useSavePiece() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }: { id?: number; body: PieceBody }) =>
      id
        ? api<Piece>(`/pieces/${id}`, { method: "PUT", body })
        : api<Piece>("/pieces", { method: "POST", body }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pieces"] });
      qc.invalidateQueries({ queryKey: ["piece"] });
    },
  });
}

/** Sends the already cropped and compressed photo (JPEG up to 300 KB) for the server to store. */
/** The "Melhorar com IA" button only exists if the server has the Gemini key. */
export function useAiPhotoConfig() {
  return useQuery({
    queryKey: ["ia-foto-config"],
    queryFn: () => api<{ active: boolean; provider: string }>("/ai/photo/config"),
    staleTime: 10 * 60_000,
    retry: false,
  });
}

/** Sends the photo to the server, which asks Gemini for the catalog version. Returns the finished image. */
export function useAiImprovePhoto() {
  return useMutation({
    mutationFn: async ({ photo, slot }: { photo: Blob; slot: string }) => {
      const form = new FormData();
      form.append("file", photo, "peca.jpg");
      const r = await api<{ image: string; type: string }>("/ai/photo/improve", { method: "POST", body: form, params: { slot } });
      const values = Uint8Array.from(atob(r.image), (c) => c.charCodeAt(0));
      return new Blob([values], { type: r.type });
    },
  });
}

export function useUploadPhoto() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, photo }: { id: number; photo: Blob }) => {
      const form = new FormData();
      form.append("file", photo, "peca.jpg");
      return api<Piece>(`/pieces/${id}/photo`, { method: "POST", body: form });
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pieces"] });
      qc.invalidateQueries({ queryKey: ["piece"] });
      qc.invalidateQueries({ queryKey: ["slot-pieces"] });
      qc.invalidateQueries({ queryKey: ["looks"] });
      qc.invalidateQueries({ queryKey: ["look"] });
      qc.invalidateQueries({ queryKey: ["schedule"] });
    },
  });
}

export function useAvailability() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, available }: { id: number; available: boolean }) =>
      api<Piece>(`/pieces/${id}/availability`, { method: "PATCH", body: { available } }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pieces"] });
      qc.invalidateQueries({ queryKey: ["piece"] });
      qc.invalidateQueries({ queryKey: ["looks"] });
      qc.invalidateQueries({ queryKey: ["schedule"] });
      qc.invalidateQueries({ queryKey: ["estatisticas"] });
    },
  });
}

export function useDeletePiece() {
  const qc = useQueryClient();
  return useMutation({
    // A piece in saved looks is only removed with confirm=true; the server marks those looks as incomplete (RN-26).
    mutationFn: ({ id, confirm }: { id: number; confirm?: boolean }) =>
      api<void>(`/pieces/${id}`, { method: "DELETE", params: { confirm: confirm || undefined } }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["pieces"] });
      qc.invalidateQueries({ queryKey: ["piece"] });
      qc.invalidateQueries({ queryKey: ["looks"] });
      qc.invalidateQueries({ queryKey: ["schedule"] });
      qc.invalidateQueries({ queryKey: ["estatisticas"] });
      qc.invalidateQueries({ queryKey: ["verdicts"] });
    },
  });
}

/** Pieces of one position, for the carousels of the Build screen (up to 100, newest first). */
export function useSlotPieces(slot: Slot) {
  return useQuery({
    queryKey: ["slot-pieces", slot],
    queryFn: () => api<Page<Piece>>("/pieces", { params: { slot, size: 100 } }),
    select: (p) => p.items,
  });
}

/** Any change to a look touches pieces (use), schedule and stats. */
function invalidateLooks(qc: ReturnType<typeof useQueryClient>) {
  for (const k of ["looks", "look", "schedule", "pieces", "piece", "slot-pieces", "estatisticas"]) {
    qc.invalidateQueries({ queryKey: [k] });
  }
}

// ---------- looks ----------
export function useLooks(favorites = false) {
  return useQuery({
    queryKey: ["looks", favorites],
    queryFn: () => api<Look[]>("/looks", { params: { favorites: favorites || undefined } }),
  });
}

export function useLook(id: number | null) {
  return useQuery({
    queryKey: ["look", id],
    queryFn: () => api<Look>(`/looks/${id}`),
    enabled: id !== null && !Number.isNaN(id),
  });
}

export function useSaveLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }: { id?: number; body: LookBody }) =>
      id ? api<Look>(`/looks/${id}`, { method: "PUT", body }) : api<Look>("/looks", { method: "POST", body }),
    onSuccess: () => invalidateLooks(qc),
  });
}

export function useSuggest() {
  return useMutation({
    mutationFn: (body: SuggestionBody) => api<Suggestion>("/suggestions", { method: "POST", body }),
  });
}

/** RN-22: "did not like" on a suggested look. Silent: the screen does not wait for the response. */
export function useRefuseLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (pieceIds: number[]) => api<void>("/suggestions/refuse", { method: "POST", body: { pieceIds } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["preferences"] }),
  });
}

export function usePreferences() {
  return useQuery({ queryKey: ["preferences"], queryFn: () => api<PreferencesPage>("/preferences/colors") });
}

export function useMarkPreference() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: PreferenceBody) => api<ColorPreference>("/preferences/colors", { method: "POST", body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["preferences"] }),
  });
}

export function useRemovePreference() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/preferences/colors/${id}`, { method: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["preferences"] }),
  });
}

export function useDeleteLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/looks/${id}`, { method: "DELETE" }),
    onSuccess: () => invalidateLooks(qc),
  });
}

export function useFavoriteLook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, favorite }: { id: number; favorite: boolean }) =>
      api<Look>(`/looks/${id}/favorite`, { method: "PATCH", body: { favorite } }),
    onSuccess: () => invalidateLooks(qc),
  });
}

/** RN-07: using marks every piece at once; releasing undoes it, also at once (RN-06). */
export function useLookUsage() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, use }: { id: number; use: boolean }) =>
      api<Look>(`/looks/${id}/${use ? "use" : "release"}`, { method: "POST" }),
    onSuccess: () => invalidateLooks(qc),
  });
}

// ---------- schedule ----------
export function useSchedule() {
  return useQuery({ queryKey: ["schedule"], queryFn: () => api<ScheduleDay[]>("/schedule") });
}

export function useBookSchedule() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ date, lookId }: { date: string; lookId: number }) =>
      api<ScheduleDay>(`/schedule/${date}`, { method: "PUT", body: { lookId } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["schedule"] }),
  });
}

export function useUnschedule() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (date: string) => api<void>(`/schedule/${date}`, { method: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["schedule"] }),
  });
}

// ---------- verdicts ----------
export function useVerdicts(pieceId: number) {
  return useQuery({
    queryKey: ["verdicts", pieceId],
    queryFn: () => api<PairVerdict[]>("/verdicts", { params: { pieceId } }),
  });
}

export function useRegisterVerdict() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: { pieceAId: number; pieceBId: number; verdict: Verdict }) =>
      api<PairVerdict>("/verdicts", { method: "POST", body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["verdicts"] }),
  });
}

export function useRemoveVerdict() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/verdicts/${id}`, { method: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["verdicts"] }),
  });
}

// ---------- stats ----------
export function useStats() {
  return useQuery({ queryKey: ["estatisticas"], queryFn: () => api<Stats>("/stats") });
}
