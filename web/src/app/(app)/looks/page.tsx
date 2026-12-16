"use client";

import Link from "next/link";
import { useState } from "react";
import { LookCard } from "@/components/look-card";
import { ScreenHeader, Loading, Chip, ErrorBanner, EmptyState, errorMessage } from "@/components/ui";
import { useLooks } from "@/lib/queries";

export default function MyLooks() {
  const [favorites, setFavorites] = useState(false);
  const looks = useLooks(favorites);

  return (
    <>
      <ScreenHeader title="Meus looks" backHref="/montar" />
      <div className="flex flex-col gap-4 px-5 py-2">
        <div className="flex gap-2">
          <Chip active={!favorites} onClick={() => setFavorites(false)}>
            Todos
          </Chip>
          <Chip active={favorites} onClick={() => setFavorites(true)}>
            Favoritos
          </Chip>
        </div>
        {looks.isPending ? (
          <Loading type="grid" />
        ) : looks.isError ? (
          <ErrorBanner message={errorMessage(looks.error)} />
        ) : looks.data.length === 0 ? (
          <EmptyState
            title={favorites ? "Nenhum favorito ainda" : "Nenhum look salvo"}
            text={favorites ? "Marque um look com o coração para achá-lo aqui." : "Monte um look e salve para reabrir depois."}
          >
            {!favorites && (
              <Link href="/build" className="mt-3 flex h-14 items-center rounded-full bg-wine px-8 text-[15px] font-medium text-on-wine">
                Montar um look
              </Link>
            )}
          </EmptyState>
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
