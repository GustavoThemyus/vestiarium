"use client";

import Link from "next/link";
import { useState } from "react";
import { Thumbnail } from "@/components/collage";
import { ScreenHeader, CARD_CLASS, Loading, Chip, ErrorBanner, EmptyState, errorMessage } from "@/components/ui";
import { useCatalog, useStats } from "@/lib/queries";
import { SLOT_LABEL } from "@/lib/types";
import { localeOf, useLang, useT } from "@/lib/i18n";

function NumberCard({ value, label }: { value: number; label: string }) {
  return (
    <div className={`${CARD_CLASS} flex-1 px-4 py-4 text-center`}>
      <p className="title-serif text-3xl">{value}</p>
      <p className="mt-1 text-xs text-ink/55">{label}</p>
    </div>
  );
}

export default function StatsPage() {
  const t = useT();
  const lang = useLang();
  const stats = useStats();
  const categories = useCatalog("categories", true);
  const [neverOnly, setNeverOnly] = useState(false);

  const items = stats.data?.items.filter((i) => !neverOnly || i.neverUsed) ?? [];

  return (
    <>
      <ScreenHeader title={t("Uso das peças")} backHref="/more" />
      <div className="flex flex-col gap-4 px-5 py-2">
        {stats.isPending ? (
          <Loading />
        ) : stats.isError ? (
          <ErrorBanner message={errorMessage(stats.error)} />
        ) : stats.data.totalPieces === 0 ? (
          <EmptyState title={t("Sem peças ainda")} text={t("Cadastre peças e marque o que você usa para ver o ranking aqui.")} />
        ) : (
          <>
            <div className="flex gap-2">
              <NumberCard value={stats.data.totalPieces} label={t("peças")} />
              <NumberCard value={stats.data.totalUses} label={t("usos")} />
              <NumberCard value={stats.data.neverUsedOnes} label={t("nunca usadas")} />
            </div>
            <div className="flex gap-2">
              <Chip active={!neverOnly} onClick={() => setNeverOnly(false)}>
                {t("Mais usadas")}
              </Chip>
              <Chip active={neverOnly} onClick={() => setNeverOnly(true)}>
                {t("Nunca usadas")}
              </Chip>
            </div>
            <ul className={`${CARD_CLASS} overflow-hidden`}>
              {items.map((i) => (
                <li key={i.id} className="border-b border-line/70 last:border-0">
                  <Link href={`/pieces/${i.id}`} className="flex items-center gap-3 px-4 py-3 active:bg-cream">
                    <Thumbnail
                      piece={{ ...i, available: true }}
                      className="h-14 w-14 shrink-0"
                    />
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-base">
                        {i.name ?? t(categories.data?.find((c) => c.id === i.categoryId)?.name ?? "Peça")}
                      </span>
                      <span className="block truncate text-xs text-ink/55">
                        {t(SLOT_LABEL[i.slot])}
                        {i.lastUse ? t(" · último uso {0}", new Date(i.lastUse + "T00:00").toLocaleDateString(localeOf(lang), { day: "2-digit", month: "2-digit" })) : " · nunca usada"}
                      </span>
                    </span>
                    <span className="title-serif shrink-0 text-2xl">{i.timesUsed}</span>
                  </Link>
                </li>
              ))}
              {items.length === 0 && <li className="px-5 py-6 text-center text-sm text-ink/55">{t("Nada por aqui.")}</li>}
            </ul>
          </>
        )}
      </div>
    </>
  );
}
