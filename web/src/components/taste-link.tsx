"use client";

import { Sparkles } from "lucide-react";
import Link from "next/link";
import { useTaste } from "@/lib/assistant";
import { useT } from "@/lib/i18n";

/**
 * Shortcut to the AI training chat, shown beside the AI buttons. Without notes it explains why the AI is generic;
 * with notes it only offers to teach more.
 */
export function TasteLink() {
  const t = useT();
  const taste = useTaste();
  if (taste.isPending || taste.isError) return null;
  const knows = taste.data.notes.length > 0;
  return (
    <Link href="/taste" className="flex min-h-11 items-center gap-2 px-2 text-xs leading-snug text-wine">
      <Sparkles size={14} aria-hidden className="shrink-0" />
      {knows ? t("Ensinar mais sobre o meu gosto") : t("A IA ainda não conhece o seu gosto. Toque para conversar com ela.")}
    </Link>
  );
}
