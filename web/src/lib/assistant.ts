/** Text AI (Gemini, free tier): registration from the photo, look names and tips, and help with the schedule. */
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "./api";
import type { Slot } from "./types";
import type { Forecast } from "./weather";

export type PieceSuggestion = {
  name: string | null;
  categoryId: number | null;
  slot: Slot | null;
  primaryColorId: number | null;
  secondaryColorId: number | null;
  patternId: number | null;
  fabricId: number | null;
  sleeveLengthId: number | null;
  formality: number | null;
  thermalBand: number | null;
  pieceLength: string | null;
  brand: string | null;
};

/** The AI buttons only show when the server has the key. */
export function useAssistantActive() {
  const q = useQuery({
    queryKey: ["ai-assistant-config"],
    queryFn: () => api<{ active: boolean }>("/ai/assistant/config"),
    staleTime: 10 * 60_000,
    retry: false,
  });
  return !!q.data?.active;
}

export function useDescribePiece() {
  return useMutation({
    mutationFn: (photo: Blob) => {
      const form = new FormData();
      form.append("file", photo, "peca.jpg");
      return api<PieceSuggestion>("/ai/assistant/piece", { method: "POST", body: form });
    },
  });
}

export function useLookNames() {
  return useMutation({
    mutationFn: (pieceIds: number[]) =>
      api<{ names: string[] }>("/ai/assistant/look-names", { method: "POST", body: { pieceIds } }),
  });
}

export function useLookTip() {
  return useMutation({ mutationFn: (id: number) => api<{ tip: string }>(`/ai/assistant/look-tip/${id}`, { method: "POST" }) });
}

export function usePickDay() {
  return useMutation({
    mutationFn: ({ date, forecast }: { date: string; forecast?: Forecast }) =>
      api<{ lookId: number; reason: string }>(`/ai/assistant/day/${date}`, {
        method: "POST",
        params: forecast ? { maxTemp: forecast.maxTemp, minTemp: forecast.minTemp } : undefined,
      }),
  });
}

export function useWeekReminders() {
  return useMutation({
    mutationFn: (forecasts?: Record<string, Forecast>) =>
      api<{ reminders: string[] }>("/ai/assistant/week", {
        method: "POST",
        body: forecasts ? { days: Object.entries(forecasts).map(([date, f]) => ({ date, ...f })) } : undefined,
      }),
  });
}

export type TasteNote = { id: number; text: string };
export type ChatMessage = { role: "user" | "ai"; text: string };

const TASTE_KEY = ["ai-taste"];

/** What the AI learned about the person's taste in the training chat. */
export function useTaste() {
  return useQuery({ queryKey: TASTE_KEY, queryFn: () => api<{ notes: TasteNote[] }>("/ai/assistant/taste") });
}

/** One turn of the training chat: the answer comes with the updated notes. */
export function useTasteChat() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (messages: ChatMessage[]) =>
      api<{ reply: string; notes: TasteNote[] }>("/ai/assistant/taste/chat", { method: "POST", body: { messages } }),
    onSuccess: (r) => qc.setQueryData(TASTE_KEY, { notes: r.notes }),
  });
}

export function useForgetTaste() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number | null) => api<void>(id === null ? "/ai/assistant/taste" : `/ai/assistant/taste/${id}`, { method: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: TASTE_KEY }),
  });
}

/** Orders the looks the rules proposed by the person's taste; `index` points into the list that was sent. */
export function useRankLooks() {
  return useMutation({
    mutationFn: (looks: number[][]) =>
      api<{ order: { index: number; reason: string }[] }>("/ai/assistant/rank", { method: "POST", body: { looks } }),
  });
}
