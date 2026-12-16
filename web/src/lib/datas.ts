/** Datas da agenda trafegam como "yyyy-MM-dd" (o servidor usa o fuso de Sao Paulo). */
export function paraIso(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const dia = String(d.getDate()).padStart(2, "0");
  return `${d.getFullYear()}-${m}-${dia}`;
}

export function deIso(iso: string): Date {
  return new Date(`${iso}T00:00:00`);
}

export function hojeIso(): string {
  return paraIso(new Date());
}

export function maisDiasIso(n: number): string {
  const d = new Date();
  d.setDate(d.getDate() + n);
  return paraIso(d);
}

export function amanhaIso(): string {
  return maisDiasIso(1);
}

/** A agenda vai até 30 dias à frente (hoje + 29). */
export const ULTIMO_DIA_DA_AGENDA = 29;

export function rotuloDia(iso: string): { principal: string; secundario: string } {
  const d = deIso(iso);
  const dia = d.toLocaleDateString("pt-BR", { day: "2-digit", month: "short" }).replace(".", "");
  const semana = d.toLocaleDateString("pt-BR", { weekday: "long" }).replace("-feira", "");
  if (iso === hojeIso()) return { principal: "Hoje", secundario: dia };
  if (iso === amanhaIso()) return { principal: "Amanhã", secundario: dia };
  return { principal: semana.charAt(0).toUpperCase() + semana.slice(1), secundario: dia };
}
