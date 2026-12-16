"use client";

import { PieceForm } from "@/components/piece-form";
import { ScreenHeader } from "@/components/ui";

export default function NewPiece() {
  return (
    <>
      <ScreenHeader title="Nova peça" backHref="/pecas" />
      <PieceForm />
    </>
  );
}
