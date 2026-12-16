"use client";

import { Check } from "lucide-react";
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
  errorMessage,
} from "@/components/ui";
import { useActivateOccasion, useCatalog, useDeleteOccasion, useOccasions, useSaveOccasion } from "@/lib/queries";
import { ENVIRONMENT_LABEL, type ThermalEnvironment, type Occasion } from "@/lib/types";
import { useT } from "@/lib/i18n";

function OccasionForm({ occasion, onDismiss }: { occasion?: Occasion; onDismiss: () => void }) {
  const t = useT();
  const categories = useCatalog("categories", true);
  const save = useSaveOccasion();
  const [name, setName] = useState(occasion?.name ?? "");
  const [formality, setFormality] = useState(occasion?.minimumFormality ?? 2);
  const [environment, setEnvironment] = useState<ThermalEnvironment>(occasion?.thermalEnvironment ?? "NEUTRO");
  const [closed, setClosed] = useState(occasion?.requiresClosedFootwear ?? false);
  const [banned, setBanned] = useState<number[]>(occasion?.bannedCategoryIds ?? []);
  const [error, setError] = useState<string | null>(null);

  async function upload(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    if (!name.trim()) return setError(t("Informe o nome"));
    try {
      await save.mutateAsync({
        id: occasion?.id,
        body: {
          name: name.trim(),
          minimumFormality: formality,
          requiresClosedFootwear: closed,
          thermalEnvironment: environment,
          bannedCategoryIds: banned,
        },
      });
      onDismiss();
    } catch (e2) {
      setError(errorMessage(e2));
    }
  }

  return (
    <form onSubmit={upload} className="flex flex-col gap-4" noValidate>
      <Field label={t("Nome")}>
        <input value={name} onChange={(e) => setName(e.target.value)} maxLength={80} className={INPUT_CLASS} autoFocus />
      </Field>
      <div className="flex flex-col gap-2">
        <h3 className="text-sm font-medium text-ink/80">{t("Formalidade mínima (1 pijama, 5 cerimônia)")}</h3>
        <div className="flex gap-2">
          {[1, 2, 3, 4, 5].map((n) => (
            <button
              key={n}
              type="button"
              onClick={() => setFormality(n)}
              className={`h-12 flex-1 rounded-full border ${
                formality === n ? "border-wine bg-wine text-on-wine" : "border-edge bg-card"
              }`}
            >
              {n}
            </button>
          ))}
        </div>
      </div>
      <div className="flex flex-col gap-2">
        <h3 className="text-sm font-medium text-ink/80">{t("Como é o ambiente?")}</h3>
        <div className="flex gap-2">
          {(Object.keys(ENVIRONMENT_LABEL) as ThermalEnvironment[]).map((a) => (
            <button
              key={a}
              type="button"
              onClick={() => setEnvironment(a)}
              className={`h-12 flex-1 rounded-full border ${
                environment === a ? "border-wine bg-wine text-on-wine" : "border-edge bg-card"
              }`}
            >
              {t(ENVIRONMENT_LABEL[a])}
            </button>
          ))}
        </div>
        <p className="text-xs text-ink/55">
          {t("Frio pede peças quentes na soma com a terceira peça; quente pede uma base leve. Com duas ocasiões opostas, o app só sugere look com terceira peça.")}
        </p>
      </div>
      <label className="flex h-12 items-center gap-3">
        <input type="checkbox" checked={closed} onChange={(e) => setClosed(e.target.checked)} className="h-6 w-6 accent-wine" />
        <span className="text-base">{t("Exige calçado fechado")}</span>
      </label>
      <div className="flex flex-col gap-2">
        <h3 className="text-sm font-medium text-ink/80">{t("Categorias proibidas")}</h3>
        <div className="flex flex-wrap gap-2">
          {categories.data
            ?.filter((c) => c.active || banned.includes(c.id))
            .map((c) => (
              <Chip
                key={c.id}
                active={banned.includes(c.id)}
                onClick={() =>
                  setBanned((current) => (current.includes(c.id) ? current.filter((x) => x !== c.id) : [...current, c.id]))
                }
              >
                {t(c.name)}
              </Chip>
            ))}
        </div>
      </div>
      {error && <ErrorBanner message={error} />}
      <Button type="submit" disabled={save.isPending}>
        <Check />
        {save.isPending ? t("Salvando…") : t("Salvar")}
      </Button>
    </form>
  );
}

export default function OccasionsPage() {
  const t = useT();
  const list = useOccasions(true);
  const categories = useCatalog("categories", true);
  const activate = useActivateOccasion();
  const remove = useDeleteOccasion();
  const [deleting, setDeleting] = useState<Occasion | null>(null);
  const [editingItem, setEditing] = useState<Occasion | "newOne" | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function toggleActive(o: Occasion) {
    setError(null);
    try {
      await activate.mutateAsync({ id: o.id, active: !o.active });
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <>
      <ScreenHeader
        title={t("Ocasiões")}
        backHref="/more"
        action={
          <button
            type="button"
            aria-label={t("Nova ocasião")}
            onClick={() => setEditing("newOne")}
            className="flex h-11 w-11 items-center justify-center rounded-full bg-wine text-on-wine"
          >
            <PlusIcon width={22} height={22} />
          </button>
        }
      />
      <div className="flex flex-col gap-4 px-5 py-2">
        <p className="px-1 text-xs leading-relaxed text-ink/55">
          {t("O dress code de cada ocasião é seu: formalidade mínima, calçado e o que não pode. Se um look quebrar a regra, o app avisa e você decide.")}
        </p>
        {error && <ErrorBanner message={error} />}
        {list.isPending ? (
          <Loading />
        ) : list.isError ? (
          <ErrorBanner message={errorMessage(list.error)} />
        ) : (
          <ul className={`${CARD_CLASS} overflow-hidden`}>
            {list.data.map((o) => (
              <li key={o.id} className="flex min-h-[4.75rem] items-center gap-3 border-b border-line/70 pl-5 pr-2 last:border-0">
                <button
                  type="button"
                  onClick={() => setEditing(o)}
                  className={`min-w-0 flex-1 py-3 text-left ${o.active ? "" : "opacity-45"}`}
                >
                  <span className="block truncate text-base">{t(o.name)}</span>
                  <span className="block text-xs text-ink/55">
                    {[
                      t("formalidade ≥ {0}", o.minimumFormality),
                      o.requiresClosedFootwear && t("calçado fechado"),
                      o.thermalEnvironment !== "NEUTRO" && t("ambiente {0}", t(ENVIRONMENT_LABEL[o.thermalEnvironment]).toLowerCase()),
                      o.bannedCategoryIds.length > 0 &&
                        t("sem {0}", o.bannedCategoryIds
                          .map((id) => t(categories.data?.find((c) => c.id === id)?.name ?? "").toLowerCase())
                          .filter(Boolean)
                          .join(", ")),
                      !o.active && t("desligada"),
                    ]
                      .filter(Boolean)
                      .join(" · ")}
                  </span>
                </button>
                <Toggle enabledOn={o.active} label={t("{0} ativa", t(o.name))} onChange={() => toggleActive(o)} />
                <button
                  type="button"
                  aria-label={t("Apagar {0}", t(o.name))}
                  onClick={() => setDeleting(o)}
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
        text={t("será apagada de vez. Isso não pode ser desfeito.")}
        onClose={() => setDeleting(null)}
        onConfirm={async () => {
          if (deleting) await remove.mutateAsync(deleting.id);
        }}
      />
      <Sheet
        open={editingItem !== null}
        onClose={() => setEditing(null)}
        title={editingItem === "newOne" ? t("Nova ocasião") : t("Editar ocasião")}
      >
        {editingItem !== null && (
          <OccasionForm
            key={editingItem === "newOne" ? "newOne" : editingItem.id}
            occasion={editingItem === "newOne" ? undefined : editingItem}
            onDismiss={() => setEditing(null)}
          />
        )}
      </Sheet>
    </>
  );
}
