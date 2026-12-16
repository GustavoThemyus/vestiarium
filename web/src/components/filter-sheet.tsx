"use client";

import { Check, Eraser } from "lucide-react";
import { useState } from "react";
import { Button, Chip, Sheet } from "@/components/ui";
import { useCatalog, useTags } from "@/lib/queries";
import { SLOTS, SLOT_LABEL, type PieceFilters, type Slot } from "@/lib/types";
import { useT } from "@/lib/i18n";

const LEVELS = [1, 2, 3, 4, 5];

function Group({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="mb-4">
      <h3 className="mb-2 text-sm text-ink/70">{title}</h3>
      <div className="rolagem-horizontal -mx-1 flex gap-2 overflow-x-auto px-1 pb-1">{children}</div>
    </section>
  );
}

/** Filter sheet. Edits a copy and only applies on "Aplicar". */
export function FilterSheet({
  open,
  initial,
  onClose,
  onApply,
}: {
  open: boolean;
  initial: PieceFilters;
  onClose: () => void;
  onApply: (f: PieceFilters) => void;
}) {
  const t = useT();
  const [f, setF] = useState<PieceFilters>(initial);
  const categories = useCatalog("categories");
  const colors = useCatalog("colors");
  const patterns = useCatalog("patterns");
  const fabrics = useCatalog("fabrics");
  const sleeves = useCatalog("sleeve-lengths");
  const tags = useTags();

  const toggle = <K extends keyof PieceFilters>(key: K, value: PieceFilters[K]) =>
    setF((current) => ({ ...current, [key]: current[key] === value ? undefined : value }));

  const toggleTag = (id: number) =>
    setF((current) => {
      const list = current.tags ?? [];
      const newOne = list.includes(id) ? list.filter((x) => x !== id) : [...list, id];
      return { ...current, tags: newOne.length ? newOne : undefined };
    });

  return (
    <Sheet open={open} onClose={onClose} title={t("Filtrar peças")}>
      <Group title={t("Categoria")}>
        {categories.data?.map((c) => (
          <Chip key={c.id} active={f.category === c.id} onClick={() => toggle("category", c.id)}>
            {t(c.name)}
          </Chip>
        ))}
      </Group>
      <Group title={t("Posição no look")}>
        {SLOTS.map((s: Slot) => (
          <Chip key={s} active={f.slot === s} onClick={() => toggle("slot", s)}>
            {t(SLOT_LABEL[s])}
          </Chip>
        ))}
      </Group>
      <Group title={t("Cor")}>
        {colors.data?.map((c) => (
          <Chip key={c.id} active={f.primaryColor === c.id} onClick={() => toggle("primaryColor", c.id)}>
            <span
              aria-hidden
              className="mr-2 inline-block h-3 w-3 rounded-full border border-black/20 align-middle"
              style={{ backgroundColor: c.hex }}
            />
            {t(c.name)}
          </Chip>
        ))}
      </Group>
      <Group title={t("Comprimento da manga")}>
        {sleeves.data?.map((m) => (
          <Chip key={m.id} active={f.sleeveLength === m.id} onClick={() => toggle("sleeveLength", m.id)}>
            {t(m.name)}
          </Chip>
        ))}
      </Group>
      <Group title={t("Estampa")}>
        {patterns.data?.map((e) => (
          <Chip key={e.id} active={f.pattern === e.id} onClick={() => toggle("pattern", e.id)}>
            {t(e.name)}
          </Chip>
        ))}
      </Group>
      <Group title={t("Tecido")}>
        {fabrics.data?.map((fabric) => (
          <Chip key={fabric.id} active={f.fabric === fabric.id} onClick={() => toggle("fabric", fabric.id)}>
            {t(fabric.name)}
          </Chip>
        ))}
      </Group>
      <Group title={t("Formalidade mínima (1 pijama, 5 cerimônia)")}>
        {LEVELS.map((n) => (
          <Chip key={n} active={f.formalityMin === n} onClick={() => toggle("formalityMin", n)}>
            {n}
          </Chip>
        ))}
      </Group>
      <Group title={t("Formalidade máxima")}>
        {LEVELS.map((n) => (
          <Chip key={n} active={f.formalityMax === n} onClick={() => toggle("formalityMax", n)}>
            {n}
          </Chip>
        ))}
      </Group>
      <Group title={t("Faixa térmica (1 ventilada, 5 agasalho)")}>
        {LEVELS.map((n) => (
          <Chip key={n} active={f.thermalBand === n} onClick={() => toggle("thermalBand", n)}>
            {n}
          </Chip>
        ))}
      </Group>
      {!!tags.data?.length && (
        <Group title={t("Etiquetas (a peça precisa ter todas)")}>
          {tags.data.map((e) => (
            <Chip key={e.id} active={!!f.tags?.includes(e.id)} onClick={() => toggleTag(e.id)}>
              {e.name}
            </Chip>
          ))}
        </Group>
      )}
      <div className="fade-above sticky bottom-0 -mx-5 mt-4 flex gap-2 bg-cream px-5 pt-2 after:absolute after:inset-x-0 after:top-full after:h-[calc(1.25rem+env(safe-area-inset-bottom))] after:bg-cream">
        <Button
          variant="secondary"
          className="flex-1"
          onClick={() => setF({ search: f.search, available: f.available })}
        >
          <Eraser />
          {t("Limpar")}
        </Button>
        <Button className="flex-1" onClick={() => onApply(f)}>
          <Check />
          {t("Aplicar")}
        </Button>
      </div>
    </Sheet>
  );
}
