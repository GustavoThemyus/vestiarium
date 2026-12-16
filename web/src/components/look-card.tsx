"use client";

import Link from "next/link";
import { Collage } from "@/components/collage";
import { HeartIcon } from "@/components/icons";
import { useOccasions } from "@/lib/queries";
import type { Look } from "@/lib/types";
import { useT } from "@/lib/i18n";

/** Look card in the list: miniature collage, name, occasions and the incomplete badge. */
export function LookCard({ look }: { look: Look }) {
  const t = useT();
  const occasions = useOccasions(true);
  const names = look.occasionIds.map((id) => occasions.data?.find((o) => o.id === id)?.name).filter(Boolean).map((n) => t(n!));
  return (
    <Link href={`/looks/${look.id}`} className="glass block rounded-3xl bg-card p-2 active:opacity-80">
      <div className="rounded-[1.25rem] bg-cream p-2">
        <Collage items={look.items} />
      </div>
      <div className="px-2 pb-1.5 pt-2.5">
        <p className="flex items-center gap-1.5 truncate text-sm font-medium">
          {look.favorite && <HeartIcon filled width={14} height={14} className="shrink-0 text-wine" aria-label={t("Favorito")} />}
          <span className="truncate">{look.name ?? t("Look sem nome")}</span>
        </p>
        <p className="truncate text-xs text-ink/55">
          {look.incomplete ? t("Incompleto: perdeu peças") : names.join(" · ") || t("{0} peças", look.items.length)}
        </p>
      </div>
    </Link>
  );
}
