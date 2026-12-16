"use client";

import { Check } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { TrashIcon, PlusIcon } from "@/components/icons";
import {
  Button,
  ScreenHeader,
  Field,
  CARD_CLASS,
  INPUT_CLASS,
  Loading,
  ConfirmDelete,
  Chip,
  ErrorBanner,
  Toggle,
  Sheet,
  EmptyState,
  errorMessage,
} from "@/components/ui";
import { useActivateCatalog, useCatalog, useDeleteCatalog, useSaveCatalog } from "@/lib/queries";
import { SLOTS, SLOT_LABEL, type CatalogBody, type CatalogItem, type CatalogRoute, type Slot } from "@/lib/types";
import { useT } from "@/lib/i18n";

const TITLES: Record<CatalogRoute, string> = {
  categories: "Categorias",
  colors: "Cores",
  patterns: "Estampas",
  fabrics: "Tecidos",
  "sleeve-lengths": "Comprimentos de manga",
};

function ItemForm({
  route,
  item,
  onSave,
  onDismiss,
}: {
  route: CatalogRoute;
  item?: CatalogItem;
  onSave: (body: CatalogBody) => Promise<void>;
  onDismiss: () => void;
}) {
  const t = useT();
  const [name, setName] = useState(item?.name ?? "");
  const [slot, setSlot] = useState<Slot | undefined>(item?.defaultSlot);
  const [hex, setHex] = useState(item?.hex ?? "#808080");
  const [neutral, setNeutral] = useState(item?.neutral ?? false);
  const [open, setAberto] = useState(item?.openFootwear ?? false);
  const [order, setOrder] = useState(item?.order?.toString() ?? "");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function upload(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    if (!name.trim()) return setError(t("Informe o nome"));
    if (route === "categories" && !slot) return setError(t("Escolha a posição padrão da categoria"));
    setSubmitting(true);
    try {
      await onSave({
        name: name.trim(),
        defaultSlot: route === "categories" ? slot : undefined,
        hex: route === "colors" ? hex : undefined,
        neutral: route === "colors" ? neutral : undefined,
        openFootwear: route === "categories" && slot === "CALCADO" ? open : undefined,
        order: route === "sleeve-lengths" && order ? Number(order) : undefined,
      });
      onDismiss();
    } catch (e2) {
      setError(errorMessage(e2));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={upload} className="flex flex-col gap-4" noValidate>
      <Field label={t("Nome")}>
        <input value={name} onChange={(e) => setName(e.target.value)} maxLength={80} className={INPUT_CLASS} autoFocus />
      </Field>

      {route === "categories" && (
        <div className="flex flex-col gap-2">
          <h3 className="text-sm font-medium text-ink/80">{t("Posição padrão no look")}</h3>
          <div className="flex flex-wrap gap-2">
            {SLOTS.map((s) => (
              <Chip key={s} active={slot === s} onClick={() => setSlot(s)}>
                {t(SLOT_LABEL[s])}
              </Chip>
            ))}
          </div>
          {slot === "CALCADO" && (
            <label className="mt-1 flex min-h-12 items-start gap-3 py-2">
              <input type="checkbox" checked={open} onChange={(e) => setAberto(e.target.checked)} className="mt-0.5 h-6 w-6 shrink-0 accent-wine" />
              <span className="text-base">
                {t("Calçado aberto")}
                <span className="block text-xs leading-relaxed text-ink/55">
                  {t("Sandália, chinelo, rasteira… Ocasiões que exigem calçado fechado, como o escritório, não sugerem estas peças.")}
                </span>
              </span>
            </label>
          )}
        </div>
      )}

      {route === "colors" && (
        <>
          <Field label={t("Cor")}>
            <div className="flex gap-2">
              <input
                type="color"
                value={hex}
                onChange={(e) => setHex(e.target.value.toUpperCase())}
                aria-label={t("Escolher cor")}
                className="h-14 w-16 rounded-2xl border border-edge bg-card p-1.5"
              />
              <input value={hex} onChange={(e) => setHex(e.target.value)} maxLength={7} className={INPUT_CLASS} />
            </div>
          </Field>
          <label className="flex h-12 items-center gap-3">
            <input type="checkbox" checked={neutral} onChange={(e) => setNeutral(e.target.checked)} className="h-6 w-6 accent-wine" />
            <span className="text-base">{t("Cor neutra (combina com tudo, exceto o que você marcou)")}</span>
          </label>
        </>
      )}

      {route === "sleeve-lengths" && (
        <Field label={t("Ordem (do mais curto ao mais longo)")}>
          <input
            value={order}
            onChange={(e) => setOrder(e.target.value.replace(/\D/g, ""))}
            inputMode="numeric"
            placeholder={item ? undefined : t("Deixe vazio para colocar no fim")}
            className={INPUT_CLASS}
          />
        </Field>
      )}

      {error && <ErrorBanner message={error} />}
      <Button type="submit" disabled={submitting}>
        <Check />
        {submitting ? t("Salvando…") : t("Salvar")}
      </Button>
    </form>
  );
}

export default function CatalogPage() {
  const t = useT();
  const { route: routeUrl } = useParams<{ route: string }>();
  const route = routeUrl as CatalogRoute;
  const isValid = route in TITLES;
  const list = useCatalog(isValid ? route : "categories", true);
  const save = useSaveCatalog(isValid ? route : "categories");
  const activate = useActivateCatalog(isValid ? route : "categories");
  const remove = useDeleteCatalog(isValid ? route : "categories");
  const [deleting, setDeleting] = useState<CatalogItem | null>(null);
  const [editingItem, setEditing] = useState<CatalogItem | "fresh" | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (!isValid) {
    return (
      <>
        <ScreenHeader title={t("Catálogo")} backHref="/more" />
        <EmptyState title={t("Lista não encontrada")}>
          <Link href="/more" className="text-wine">
            {t("Voltar")}
          </Link>
        </EmptyState>
      </>
    );
  }

  async function toggleActive(item: CatalogItem) {
    setError(null);
    try {
      await activate.mutateAsync({ id: item.id, active: !item.active });
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <>
      <ScreenHeader
        title={t(TITLES[route])}
        backHref="/more"
        action={
          <button
            type="button"
            aria-label={t("Novo valor")}
            onClick={() => setEditing("fresh")}
            className="flex h-11 w-11 items-center justify-center rounded-full bg-wine text-on-wine"
          >
            <PlusIcon width={22} height={22} />
          </button>
        }
      />
      <div className="flex flex-col gap-4 px-5 py-2">
        <p className="px-1 text-xs leading-relaxed text-ink/55">
          {t("Desligar tira o valor do cadastro novo e mantém nas peças antigas. Apagar remove de vez, e só é possível se nenhuma peça usar o valor.")}
        </p>
        {error && <ErrorBanner message={error} />}
        {list.isPending ? (
          <Loading />
        ) : list.isError ? (
          <ErrorBanner message={errorMessage(list.error)} />
        ) : (
          <ul className={`${CARD_CLASS} overflow-hidden`}>
            {list.data.map((item) => (
              <li
                key={item.id}
                className="flex min-h-[4.25rem] items-center gap-3 border-b border-line/70 pl-5 pr-2 last:border-0"
              >
                {item.hex && (
                  <span
                    aria-hidden
                    className="h-7 w-7 shrink-0 rounded-full border border-black/15"
                    style={{ backgroundColor: item.hex }}
                  />
                )}
                <button
                  type="button"
                  onClick={() => setEditing(item)}
                  className={`min-w-0 flex-1 py-3 text-left ${item.active ? "" : "opacity-45"}`}
                >
                  <span className="block truncate text-base">{t(item.name)}</span>
                  <span className="block truncate text-xs text-ink/55">
                    {[
                      item.defaultSlot && t(SLOT_LABEL[item.defaultSlot]),
                      item.neutral && "neutral",
                      item.openFootwear && t("calçado aberto"),
                      !item.active && "desligada",
                    ]
                      .filter(Boolean)
                      .join(" · ")}
                  </span>
                </button>
                <Toggle enabledOn={item.active} label={t("{0} ativo", t(item.name))} onChange={() => toggleActive(item)} />
                <button
                  type="button"
                  aria-label={t("Apagar {0}", t(item.name))}
                  onClick={() => setDeleting(item)}
                  className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-ink/50 active:bg-line/50"
                >
                  <TrashIcon width={20} height={20} />
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>

      <ConfirmDelete
        target={deleting ? t(deleting.name) : null}
        text={t("será apagado de vez. Isso não pode ser desfeito.")}
        onClose={() => setDeleting(null)}
        onConfirm={async () => {
          if (deleting) await remove.mutateAsync(deleting.id);
        }}
      />
      <Sheet
        open={editingItem !== null}
        onClose={() => setEditing(null)}
        title={editingItem === "fresh" ? t("Novo valor") : t("Editar valor")}
      >
        {editingItem !== null && (
          <ItemForm
            key={editingItem === "fresh" ? "fresh" : editingItem.id}
            route={route}
            item={editingItem === "fresh" ? undefined : editingItem}
            onDismiss={() => setEditing(null)}
            onSave={async (body) => {
              await save.mutateAsync({ id: editingItem === "fresh" ? undefined : editingItem.id, body });
            }}
          />
        )}
      </Sheet>
    </>
  );
}
