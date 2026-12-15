"use client";

import { PecaForm } from "@/components/peca-form";
import { CabecalhoTela } from "@/components/ui";

export default function NovaPeca() {
  return (
    <>
      <CabecalhoTela titulo="Nova peça" voltar="/pecas" />
      <PecaForm />
    </>
  );
}
