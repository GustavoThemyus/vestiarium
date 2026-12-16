"use client";

import { PieceForm } from "@/components/piece-form";
import { ScreenHeader } from "@/components/ui";
import { useT } from "@/lib/i18n";

export default function NewPiece() {
  const t = useT();
  return (
    <>
      <ScreenHeader title={t("Nova peça")} backHref="/pieces" />
      <PieceForm />
    </>
  );
}
