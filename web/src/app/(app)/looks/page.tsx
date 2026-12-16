"use client";

import Link from "next/link";
import { useState } from "react";
import { LookCard } from "@/components/look-card";
import { CabecalhoTela, Carregando, Chip, Erro, Vazio, mensagemDeErro } from "@/components/ui";
import { useLooks } from "@/lib/queries";

export default function MeusLooks() {
  const [favoritos, setFavoritos] = useState(false);
  const looks = useLooks(favoritos);

  return (
    <>
      <CabecalhoTela titulo="Meus looks" voltar="/montar" />
      <div className="flex flex-col gap-4 px-5 py-2">
        <div className="flex gap-2">
          <Chip ativo={!favoritos} onClick={() => setFavoritos(false)}>
            Todos
          </Chip>
          <Chip ativo={favoritos} onClick={() => setFavoritos(true)}>
            Favoritos
          </Chip>
        </div>
        {looks.isPending ? (
          <Carregando tipo="grade" />
        ) : looks.isError ? (
          <Erro mensagem={mensagemDeErro(looks.error)} />
        ) : looks.data.length === 0 ? (
          <Vazio
            titulo={favoritos ? "Nenhum favorito ainda" : "Nenhum look salvo"}
            texto={favoritos ? "Marque um look com o coração para achá-lo aqui." : "Monte um look e salve para reabrir depois."}
          >
            {!favoritos && (
              <Link href="/montar" className="mt-3 flex h-14 items-center rounded-full bg-vinho px-8 text-[15px] font-medium text-sobre-vinho">
                Montar um look
              </Link>
            )}
          </Vazio>
        ) : (
          <ul className="grid grid-cols-2 gap-3">
            {looks.data.map((l) => (
              <li key={l.id}>
                <LookCard look={l} />
              </li>
            ))}
          </ul>
        )}
      </div>
    </>
  );
}
