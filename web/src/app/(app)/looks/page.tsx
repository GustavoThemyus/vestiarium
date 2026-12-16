"use client";

import { Layers } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { LookCard } from "@/components/look-card";
import { ScreenHeader, Loading, Chip, ErrorBanner, EmptyState, errorMessage } from "@/components/ui";
import { useLooks } from "@/lib/queries";
import { useT } from "@/lib/i18n";

export default function MyLooks() {
  const t = useT();
  const [favorites, setFavorites] = useState(false);
  const looks = useLooks(favorites);

  return (
    <>
      <ScreenHeader title={t("Meus looks")} backHref="/build" />
      <div className="flex flex-col gap-4 px-5 py-2">
        <div className="flex gap-2">
          <Chip active={!favorites} onClick={() => setFavorites(false)}>
            {t("Todos")}
          </Chip>
          <Chip active={favorites} onClick={() => setFavorites(true)}>
            {t("Favoritos")}
          </Chip>
        </div>
        {looks.isPending ? (
          <Loading type="grid" />
        ) : looks.isError ? (
          <ErrorBanner message={errorMessage(looks.error)} />
        ) : looks.data.length === 0 ? (
          <EmptyState
            title={favorites ? t("Nenhum favorito ainda") : t("Nenhum look salvo")}
            text={favorites ? t("Marque um look com o coração para achá-lo aqui.") : t("Monte um look e salve para reabrir depois.")}
          >
            {!favorites && (
              <Link href="/build" className="mt-3 flex h-14 items-center gap-2 rounded-full bg-wine px-8 text-[15px] font-medium text-on-wine">
                <Layers size={20} />
                {t("Montar um look")}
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
