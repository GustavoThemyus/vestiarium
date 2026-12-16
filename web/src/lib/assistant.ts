/** Text AI (Gemini, free tier): registration from the photo, look names and tips, and help with the schedule. */
import { useMutation, useQuery } from "@tanstack/react-query";
import { api } from "./api";
import type { Slot } from "./types";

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
    mutationFn: (date: string) => api<{ lookId: number; reason: string }>(`/ai/assistant/day/${date}`, { method: "POST" }),
  });
}

export function useWeekReminders() {
  return useMutation({ mutationFn: () => api<{ reminders: string[] }>("/ai/assistant/week", { method: "POST" }) });
}
