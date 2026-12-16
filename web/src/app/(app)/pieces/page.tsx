"use client";

import { ChevronDown, Plus } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { FilterSheet } from "@/components/filter-sheet";
import { PieceCard } from "@/components/piece-card";
import { Button, ScreenHeader, Loading, Chip, ErrorBanner, EmptyState, errorMessage } from "@/components/ui";
import { filterFromUrl, filterToQuery } from "@/lib/filters";
import { useCatalog, useTags, usePieces } from "@/lib/queries";
import { SearchIcon, FilterIcon, PlusIcon } from "@/components/icons";
import { SLOT_LABEL, type PieceFilters } from "@/lib/types";
import { useT } from "@/lib/i18n";

function Grid() {
  const t = useT();
  const router = useRouter();
  const params = useSearchParams();
  const filter = filterFromUrl(params);
  const [open, setAberto] = useState(false);
  // the sheet restarts from the URL filter every time it opens
  const [version, setVersion] = useState(0);

  const pieces = usePieces(filter);
  const categories = useCatalog("categories", true);
  const colors = useCatalog("colors", true);
  const patterns = useCatalog("patterns", true);
  const fabrics = useCatalog("fabrics", true);
  const sleeves = useCatalog("sleeve-lengths", true);
  const tags = useTags();

  const apply = (f: PieceFilters) => router.replace(`/pieces${filterToQuery(f)}`);
  const name = (list: { id: number; name: string }[] | undefined, id: number) =>
    t(list?.find((x) => x.id === id)?.name ?? "?");

  // Active filters as chips removable one by one (RF-15).
  const activeOnes: { key: string; label: string; removeItem: () => void }[] = [];
  const remove = (partial: Partial<PieceFilters>) => () => apply({ ...filter, ...partial });
  if (filter.category) activeOnes.push({ key: "cat", label: name(categories.data, filter.category), removeItem: remove({ category: undefined }) });
  if (filter.slot) activeOnes.push({ key: "slot", label: t(SLOT_LABEL[filter.slot]), removeItem: remove({ slot: undefined }) });
  if (filter.primaryColor) activeOnes.push({ key: "color", label: name(colors.data, filter.primaryColor), removeItem: remove({ primaryColor: undefined }) });
  if (filter.sleeveLength) activeOnes.push({ key: "manga", label: t("Manga {0}", name(sleeves.data, filter.sleeveLength).toLowerCase()), removeItem: remove({ sleeveLength: undefined }) });
  if (filter.pattern) activeOnes.push({ key: "est", label: name(patterns.data, filter.pattern), removeItem: remove({ pattern: undefined }) });
  if (filter.fabric) activeOnes.push({ key: "tec", label: name(fabrics.data, filter.fabric), removeItem: remove({ fabric: undefined }) });
  if (filter.formalityMin) activeOnes.push({ key: "fmin", label: t("Formalidade ≥ {0}", filter.formalityMin), removeItem: remove({ formalityMin: undefined }) });
  if (filter.formalityMax) activeOnes.push({ key: "fmax", label: t("Formalidade ≤ {0}", filter.formalityMax), removeItem: remove({ formalityMax: undefined }) });
  if (filter.thermalBand) activeOnes.push({ key: "ft", label: t("Térmica {0}", filter.thermalBand), removeItem: remove({ thermalBand: undefined }) });
  filter.tags?.forEach((id) =>
    activeOnes.push({
      key: `et${id}`,
      label: `#${tags.data?.find((x) => x.id === id)?.name ?? "?"}`,
      removeItem: () => {
        const rest = filter.tags?.filter((x) => x !== id);
        apply({ ...filter, tags: rest?.length ? rest : undefined });
      },
    }),
  );

  const items = pieces.data?.pages.flatMap((p) => p.items) ?? [];
  const total = pieces.data?.pages[0]?.total ?? 0;

  return (
    <>
      <ScreenHeader
        title={t("Minhas peças")}
        action={
          <Link
            href="/pieces/new"
            aria-label={t("Cadastrar peça")}
            className="flex h-12 w-12 items-center justify-center rounded-full bg-wine text-on-wine active:bg-wine-dark"
          >
            <PlusIcon width={24} height={24} />
          </Link>
        }
      />

      <div className="flex flex-col gap-3 px-5 pt-1">
        <form
          role="search"
          className="relative"
          onSubmit={(e) => {
            e.preventDefault();
            const term = String(new FormData(e.currentTarget).get("search") ?? "").trim();
            apply({ ...filter, search: term || undefined });
          }}
        >
          <SearchIcon width={20} height={20} className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-ink/40" />
          <input
            key={filter.search ?? ""}
            name="search"
            type="search"
            defaultValue={filter.search ?? ""}
            placeholder={t("Buscar por nome ou etiqueta")}
            className="h-12 w-full rounded-full border border-edge bg-card pl-12 pr-4 text-base outline-none placeholder:text-ink/40 focus:border-wine focus:ring-1 focus:ring-wine"
          />
        </form>

        <div className="rolagem-horizontal -mx-5 flex gap-2 overflow-x-auto px-5">
          <Chip
            onClick={() => {
              setVersion((v) => v + 1);
              setAberto(true);
            }}
          >
            <span className="flex items-center gap-2">
              <FilterIcon width={18} height={18} />
              {t("Filtros")}{activeOnes.length ? ` · ${activeOnes.length}` : ""}
            </span>
          </Chip>
          <Chip
            active={!!filter.available}
            onClick={() => apply({ ...filter, available: filter.available ? undefined : true })}
          >
            {t("Só disponíveis")}
          </Chip>
          {activeOnes.map((a) => (
            <Chip key={a.key} active onRemove={a.removeItem}>
              {a.label}
            </Chip>
          ))}
          {filter.search && (
            <Chip active onRemove={() => apply({ ...filter, search: undefined })}>
              “{filter.search}”
            </Chip>
          )}
        </div>
      </div>

      {pieces.isPending ? (
        <Loading type="grid" text={t("Carregando suas peças…")} className="px-5 pt-4" />
      ) : pieces.isError ? (
        <div className="p-4">
          <ErrorBanner message={errorMessage(pieces.error)} />
        </div>
      ) : items.length === 0 ? (
        <EmptyState
          title={activeOnes.length || filter.search || filter.available ? t("Nenhuma peça com esses filtros") : t("Seu armário está vazio")}
          text={
            activeOnes.length || filter.search || filter.available
              ? t("Remova algum filtro para ver mais peças.")
              : t("Cadastre a primeira peça: foto, categoria e pronto.")
          }
        >
          {!(activeOnes.length || filter.search || filter.available) && (
            <Link href="/pieces/new" className="mt-3 flex h-14 items-center gap-2 rounded-full bg-wine px-8 text-[15px] font-medium text-on-wine">
              <Plus size={20} />
              {t("Cadastrar peça")}
            </Link>
          )}
        </EmptyState>
      ) : (
        <div className="px-5 pb-4 pt-4">
          <p className="mb-3 text-sm text-ink/55">
            {total} {total === 1 ? t("peça") : t("peças")}
          </p>
          <ul className="grid grid-cols-2 gap-3">
            {items.map((p) => (
              <li key={p.id}>
                <PieceCard piece={p} categories={categories.data ?? []} colors={colors.data ?? []} />
              </li>
            ))}
          </ul>
          {pieces.hasNextPage && (
            <Button
              variant="secondary"
              className="mt-4 w-full"
              disabled={pieces.isFetchingNextPage}
              onClick={() => pieces.fetchNextPage()}
            >
              <ChevronDown />
              {pieces.isFetchingNextPage ? t("Carregando…") : t("Carregar mais")}
            </Button>
          )}
        </div>
      )}

      <FilterSheet
        key={version}
        open={open}
        initial={filter}
        onClose={() => setAberto(false)}
        onApply={(f) => {
          setAberto(false);
          apply(f);
        }}
      />
    </>
  );
}

export default function PiecesPage() {
  return (
    <Suspense fallback={<Loading type="screen" />}>
      <Grid />
    </Suspense>
  );
}
