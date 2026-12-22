"use client";

import { Check, CopyPlus, LoaderCircle, Plus, ScanSearch, WandSparkles, Sparkles } from "lucide-react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { type Resolver, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { CameraIcon, ImageIcon } from "@/components/icons";
import { Loading, Button, Field, INPUT_CLASS, Chip, ErrorBanner, errorMessage } from "@/components/ui";
import { dominantColor, closestColor } from "@/lib/color";
import { finishAiPhoto, standardizePhoto, preparePhoto, shrinkPhoto } from "@/lib/image";
import { useAssistantActive, useDescribePiece } from "@/lib/assistant";
import { useCatalog, useCreateTag, useUploadPhoto, useTags, useAiPhotoConfig, useAiImprovePhoto, useSavePiece } from "@/lib/queries";
import { SLOTS, SLOT_LABEL, type Piece, type PieceBody, type Slot } from "@/lib/types";
import { useT } from "@/lib/i18n";

const schema = z.object({
  categoryId: z.number("Escolha a categoria"),
  slot: z.enum(SLOTS).optional(),
  name: z.string().max(120, "Nome com no máximo 120 caracteres").optional(),
  primaryColorId: z.number().optional(),
  secondaryColorId: z.number().optional(),
  patternId: z.number().optional(),
  fabricId: z.number().optional(),
  secondaryFabricId: z.number().optional(),
  sleeveLengthId: z.number().optional(),
  formality: z.number().min(1).max(5).optional(),
  thermalBand: z.number().min(1).max(5).optional(),
  pieceLength: z.string().max(30).optional(),
  brand: z.string().max(80).optional(),
  wornAlone: z.boolean(),
  aloneNotApplicable: z.boolean(),
  tagIds: z.array(z.number()),
});
type Values = z.infer<typeof schema>;

const EMPTY: Partial<Values> = { wornAlone: true, aloneNotApplicable: false, tagIds: [] };

// Trousers, footwear, bag and accessory have no sleeve and are not "worn alone": the form already sets that.
const SLOTS_WITHOUT_SLEEVE_OR_ALONE: Slot[] = ["BASE", "CALCADO", "BOLSA", "ACESSORIO"];
const withoutAccents = (t: string) => t.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

function valuesOf(p: Piece): Partial<Values> {
  return {
    categoryId: p.categoryId ?? undefined,
    slot: p.slot,
    name: p.name ?? "",
    primaryColorId: p.primaryColorId ?? undefined,
    secondaryColorId: p.secondaryColorId ?? undefined,
    patternId: p.patternId ?? undefined,
    fabricId: p.fabricId ?? undefined,
    secondaryFabricId: p.secondaryFabricId ?? undefined,
    sleeveLengthId: p.sleeveLengthId ?? undefined,
    formality: p.formality ?? undefined,
    thermalBand: p.thermalBand ?? undefined,
    pieceLength: p.pieceLength ?? "",
    brand: p.brand ?? "",
    wornAlone: p.wornAlone,
    aloneNotApplicable: p.aloneNotApplicable,
    tagIds: p.tagIds,
  };
}

function ChoiceGroup({
  options,
  value,
  onChange,
  color,
}: {
  options: { id: number; name: string; hex?: string }[];
  value: number | undefined;
  onChange: (id: number | undefined) => void;
  color?: boolean;
}) {
  const t = useT();
  return (
    <div className="flex flex-wrap gap-2">
      {options.map((o) => (
        <Chip key={o.id} active={value === o.id} onClick={() => onChange(value === o.id ? undefined : o.id)}>
          {color && (
            <span
              aria-hidden
              className="mr-2 inline-block h-3.5 w-3.5 rounded-full border border-black/15 align-middle"
              style={{ backgroundColor: o.hex }}
            />
          )}
          {t(o.name)}
        </Chip>
      ))}
    </div>
  );
}

function Level({ value, onChange }: { value: number | undefined; onChange: (n: number | undefined) => void }) {
  return (
    <div className="flex gap-2">
      {[1, 2, 3, 4, 5].map((n) => (
        <button
          key={n}
          type="button"
          onClick={() => onChange(value === n ? undefined : n)}
          className={`h-12 flex-1 rounded-full border text-base ${
            value === n ? "border-wine bg-wine text-on-wine" : "border-edge bg-card"
          }`}
        >
          {n}
        </button>
      ))}
    </div>
  );
}

/**
 * Quick registration (RF-09, RNF-01): photo, category and save. Everything else is under "Mais detalhes". When
 * creating there is "Salvar e cadastrar outra" to add several pieces in a row (RF-10).
 */
export function PieceForm({ piece }: { piece?: Piece }) {
  const t = useT();
  const router = useRouter();
  const editingItem = !!piece;
  const categories = useCatalog("categories");
  const colors = useCatalog("colors");
  const patterns = useCatalog("patterns");
  const fabrics = useCatalog("fabrics");
  const sleeves = useCatalog("sleeve-lengths");
  const tags = useTags();
  const createTag = useCreateTag();
  const save = useSavePiece();
  const uploadPhoto = useUploadPhoto();
  const aiConfig = useAiPhotoConfig();
  const aiImprove = useAiImprovePhoto();
  const assistantOn = useAssistantActive();
  const describe = useDescribePiece();
  const [describeNote, setDescribeNote] = useState<{ ok: boolean; text: string } | null>(null);
  const moreDetails = useRef<HTMLDetailsElement>(null);

  const { control, handleSubmit, setValue, register, reset, formState } = useForm<Values>({
    resolver: zodResolver(schema) as Resolver<Values>,
    defaultValues: piece ? valuesOf(piece) : EMPTY,
  });
  const v = useWatch({ control }) as Partial<Values>;
  const set = <K extends keyof Values>(k: K, value: Values[K] | undefined) =>
    // cast: RHF does not accept undefined on a required field, but clearing a choice is valid here
    setValue(k, value as never, { shouldValidate: formState.isSubmitted, shouldDirty: true });

  const [preview, setPreview] = useState<string | null>(piece?.photoUrl ?? null);
  const [photo, setPhoto] = useState<Blob | null>(null);
  // the two versions of the new photo: the standardized one (cut out, 4:5, white background) and the original (square); null = could not cut it out
  const [versions, setVersions] = useState<{ original: Blob; standard: Blob | null; ia: Blob | null; file: File } | null>(null);
  const [currentVersion, setCurrentVersion] = useState<"standard" | "original" | "ia">("original");
  const [showingStandard, setShowingStandard] = useState(false);
  // if the piece was saved but the photo failed, trying again updates the same piece instead of duplicating
  const [savedId, setSavedId] = useState<number | null>(null);
  const [processing, setProcessing] = useState(false);
  const [suggestedColor, setSuggestedColor] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  // shown next to the AI button: the general error sits at the end of the form, off screen
  const [aiError, setAiError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [newTag, setNewTag] = useState("");
  const camera = useRef<HTMLInputElement>(null);
  const gallery = useRef<HTMLInputElement>(null);

  const chosenCategory = categories.data?.find((c) => c.id === v.categoryId);
  const effectiveSlot: Slot | undefined = v.slot ?? chosenCategory?.defaultSlot;

  const sleeveNotApplicable = sleeves.data?.find((m) => withoutAccents(m.name) === "nao se enquadra");

  /** When the piece position changes, adjusts sleeve and "can be worn alone" to what makes sense for it. */
  function applySlotDefaults(slot: Slot | undefined) {
    if (!slot) return;
    const noSleeve = SLOTS_WITHOUT_SLEEVE_OR_ALONE.includes(slot);
    if (sleeveNotApplicable) {
      if (noSleeve) set("sleeveLengthId", sleeveNotApplicable.id);
      else if (v.sleeveLengthId === sleeveNotApplicable.id) set("sleeveLengthId", undefined);
    }
    set("aloneNotApplicable", noSleeve);
    if (noSleeve) set("wornAlone", true);
  }

  function pickVersion(blob: Blob, which: "standard" | "original" | "ia") {
    setPhoto(blob);
    setCurrentVersion(which);
    setShowingStandard(which !== "original");
    setPreview((oldOne) => {
      if (oldOne?.startsWith("blob:")) URL.revokeObjectURL(oldOne);
      return URL.createObjectURL(blob);
    });
  }

  async function improve() {
    if (!versions || !effectiveSlot) return;
    setAiError(null);
    try {
      const generated = await aiImprove.mutateAsync({ photo: await shrinkPhoto(versions.file), slot: effectiveSlot });
      const finalBlob = await finishAiPhoto(generated);
      setVersions({ ...versions, ia: finalBlob });
      pickVersion(finalBlob, "ia");
    } catch (e) {
      setAiError(errorMessage(e));
    }
  }

  /** Fills what is still empty with what the AI sees in the photo; the color also replaces the app's own guess. */
  async function fillFromPhoto() {
    if (!versions) return;
    setDescribeNote(null);
    try {
      const s = await describe.mutateAsync(await shrinkPhoto(versions.file));
      let slot = effectiveSlot;
      if (!v.categoryId && s.categoryId) {
        set("categoryId", s.categoryId);
        slot = s.slot ?? undefined;
        applySlotDefaults(slot);
      }
      if (s.primaryColorId) {
        set("primaryColorId", s.primaryColorId);
        setSuggestedColor(colors.data?.find((c) => c.id === s.primaryColorId)?.name ?? null);
      }
      const hasSleeve = !slot || !SLOTS_WITHOUT_SLEEVE_OR_ALONE.includes(slot);
      if (!v.secondaryColorId && s.secondaryColorId) set("secondaryColorId", s.secondaryColorId);
      if (!v.patternId && s.patternId) set("patternId", s.patternId);
      if (!v.fabricId && s.fabricId) set("fabricId", s.fabricId);
      if (hasSleeve && !v.sleeveLengthId && s.sleeveLengthId) set("sleeveLengthId", s.sleeveLengthId);
      if (!v.formality && s.formality) set("formality", s.formality);
      if (!v.thermalBand && s.thermalBand) set("thermalBand", s.thermalBand);
      if (!v.pieceLength && s.pieceLength) set("pieceLength", s.pieceLength);
      if (!v.brand && s.brand) set("brand", s.brand);
      if (!v.name && s.name) set("name", s.name);
      if (moreDetails.current) moreDetails.current.open = true;
      setDescribeNote({ ok: true, text: t("Preenchido pela IA. Confira antes de salvar.") });
    } catch (e) {
      setDescribeNote({ ok: false, text: errorMessage(e) });
    }
  }

  async function onPickPhoto(file: File | undefined) {
    if (!file) return;
    setError(null);
    setAiError(null);
    setDescribeNote(null);
    setProcessing(true);
    try {
      const ready = await preparePhoto(file);
      let standard: Blob | null = null;
      try {
        standard = await standardizePhoto(file);
      } catch {
        standard = null; // if the cutout fails for any reason, the original photo still applies
      }
      setVersions({ original: ready, standard, ia: null, file });
      pickVersion(standard ?? ready, standard ? "standard" : "original");
      const rgb = await dominantColor(ready);
      const palette = colors.data ?? [];
      const suggested = rgb ? closestColor(rgb, palette) : null;
      if (suggested) {
        set("primaryColorId", suggested.id);
        setSuggestedColor(suggested.name);
      } else {
        setSuggestedColor(null);
      }
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setProcessing(false);
    }
  }

  async function addTag() {
    const name = newTag.trim();
    if (!name) return;
    try {
      const e = await createTag.mutateAsync(name);
      const currentOnes = v.tagIds ?? [];
      if (!currentOnes.includes(e.id)) set("tagIds", [...currentOnes, e.id]);
      setNewTag("");
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  function bodyOf(d: Values): PieceBody {
    return {
      categoryId: d.categoryId,
      slot: d.slot ?? chosenCategory?.defaultSlot,
      name: d.name?.trim() || undefined,
      primaryColorId: d.primaryColorId ?? null,
      secondaryColorId: d.secondaryColorId ?? null,
      patternId: d.patternId ?? null,
      fabricId: d.fabricId ?? null,
      secondaryFabricId: d.fabricId && d.secondaryFabricId !== d.fabricId ? (d.secondaryFabricId ?? null) : null,
      sleeveLengthId: d.sleeveLengthId ?? null,
      formality: d.formality ?? null,
      thermalBand: d.thermalBand ?? null,
      pieceLength: d.pieceLength?.trim() || undefined,
      brand: d.brand?.trim() || undefined,
      wornAlone: d.wornAlone,
      aloneNotApplicable: d.aloneNotApplicable,
      // the new photo goes up through POST /pieces/{id}/photo right after saving; here we only keep the current one
      photoUrl: piece?.photoUrl ?? undefined,
      tagIds: d.tagIds,
    };
  }

  const upload = (other: boolean) =>
    handleSubmit(async (values) => {
      setError(null);
      setNotice(null);
      try {
        const savedLook = await save.mutateAsync({ id: piece?.id ?? savedId ?? undefined, body: bodyOf(values) });
        if (photo) {
          setSavedId(savedLook.id);
          try {
            await uploadPhoto.mutateAsync({ id: savedLook.id, photo });
          } catch (e) {
            setError(t("A peça foi salva, mas a foto não subiu: {0} Toque em salvar para tentar de novo.", errorMessage(e)));
            return;
          }
        }
        setSavedId(null);
        setPhoto(null);
        if (other) {
          reset(EMPTY);
          setPreview(null);
          setSuggestedColor(null);
          setNotice(t("Peça salva. Pode cadastrar a próxima."));
          window.scrollTo({ top: 0, behavior: "smooth" });
        } else {
          router.push(editingItem ? `/pieces/${piece!.id}` : "/pieces");
        }
      } catch (e) {
        setError(errorMessage(e));
      }
    });

  const primaryColor = colors.data?.find((c) => c.id === v.primaryColorId);

  return (
    <form onSubmit={upload(false)} className="flex flex-col gap-4 px-5 py-2" noValidate>
      {notice && (
        <p role="status" className="rounded-2xl bg-green-50 dark:bg-green-950/50 px-4 py-3 text-sm text-green-800 dark:text-green-200">
          {notice}
        </p>
      )}

        <section aria-label={t("Foto")} className="glass flex flex-col gap-3 rounded-3xl bg-card p-2 pb-4">
          <div className={`flex w-full items-center justify-center overflow-hidden rounded-[1.25rem] bg-cream ${showingStandard ? "aspect-[4/5]" : "aspect-square"}`}>
            {preview ? (
              // eslint-disable-next-line @next/next/no-img-element
              <img src={preview} alt={t("Prévia da peça")} className="h-full w-full object-cover" />
            ) : (
              <p className="px-6 text-center text-sm text-ink/60">
                {processing ? t("Preparando a foto…") : t("Peça esticada, fundo liso e luz de janela deixam a foto mais bonita.")}
              </p>
            )}
          </div>
          {versions && (versions.standard || versions.ia) && (
            <div className="flex flex-wrap gap-2 px-3" role="group" aria-label={t("Versão da foto")}>
              {versions.standard && (
                <Chip active={currentVersion === "standard"} onClick={() => pickVersion(versions.standard!, "standard")}>
                  {t("Padronizada")}
                </Chip>
              )}
              {versions.ia && (
                <Chip active={currentVersion === "ia"} onClick={() => pickVersion(versions.ia!, "ia")}>
                  <Sparkles size={14} aria-hidden className="mr-1.5 inline-block align-[-2px]" />
                  {t("IA")}
                </Chip>
              )}
              <Chip active={currentVersion === "original"} onClick={() => pickVersion(versions.original, "original")}>
                {t("Original")}
              </Chip>
            </div>
          )}
          {versions && assistantOn && (
            <div className="flex flex-col gap-1 px-3">
              <Button variant="secondary" onClick={fillFromPhoto} disabled={processing || describe.isPending}>
                {describe.isPending ? <LoaderCircle className="animate-spin" /> : <ScanSearch />}
                {describe.isPending ? t("A IA está olhando a foto…") : t("Preencher detalhes com IA")}
              </Button>
              {describeNote && !describeNote.ok && <ErrorBanner message={describeNote.text} />}
              {describeNote?.ok && <p role="status" className="px-2 text-xs font-medium text-ink/70">{describeNote.text}</p>}
              <p className="px-2 text-xs text-ink/55">{t("Usa o Gemini na cota gratuita: o Google pode usar o que é enviado para melhorar os produtos dele.")}</p>
            </div>
          )}
          {versions && aiConfig.data?.active && (
            <div className="flex flex-col gap-1 px-3">
              <Button variant="secondary" onClick={improve} disabled={processing || aiImprove.isPending || !effectiveSlot}>
                {aiImprove.isPending ? <LoaderCircle className="animate-spin" /> : <WandSparkles />}
                {aiImprove.isPending ? t("A IA está arrumando a foto…") : versions.ia ? t("Refazer com IA") : t("Melhorar com IA")}
              </Button>
              {!effectiveSlot && <p className="px-2 text-xs font-medium text-ink/70">{t("Escolha a categoria abaixo para a IA saber que tipo de peça é.")}</p>}
              {aiError && <ErrorBanner message={aiError} />}
              <p className="px-2 text-xs text-ink/55">{t("Esta foto é enviada à IA da Cloudflare. Pode levar até meio minuto.")}</p>
            </div>
          )}
          {versions && !versions.standard && (
            <p className="px-5 text-xs text-ink/60">
              {t("Não consegui separar a peça do fundo (peça da cor do fundo ou fundo cheio de coisas). Usei a foto original.")}
            </p>
          )}
          <div className="flex gap-2 px-3">
            <Button className="flex-1" onClick={() => camera.current?.click()} disabled={processing}>
              <CameraIcon width={20} height={20} />
              {t("Tirar foto")}
            </Button>
            <Button variant="secondary" className="flex-1" onClick={() => gallery.current?.click()} disabled={processing}>
              <ImageIcon width={20} height={20} />
              {t("Galeria")}
            </Button>
          </div>
          <input
            ref={camera}
            type="file"
            accept="image/*"
            capture="environment"
            hidden
            onChange={(e) => {
              onPickPhoto(e.target.files?.[0]);
              e.target.value = "";
            }}
          />
          <input
            ref={gallery}
            type="file"
            accept="image/*"
            hidden
            onChange={(e) => {
              onPickPhoto(e.target.files?.[0]);
              e.target.value = "";
            }}
          />
          <p className="px-5 text-xs text-ink/55">
            {t("A peça é recortada do fundo, centralizada em uma moldura 4:5 branca com sombra e reduzida para até 300 KB no seu celular antes de subir. Peça esticada em fundo liso fica melhor.")}
          </p>
        </section>

      <section aria-label={t("Categoria")} className="glass flex flex-col gap-3 rounded-3xl bg-card p-5">
        <h2 className="text-base font-medium">{t("Categoria")}</h2>
        {categories.isPending ? (
          <Loading type="chips" text={t("Carregando categorias…")} />
        ) : (
          <ChoiceGroup
            options={categories.data ?? []}
            value={v.categoryId}
            onChange={(id) => {
              set("categoryId", id);
              set("slot", undefined);
              applySlotDefaults(categories.data?.find((c) => c.id === id)?.defaultSlot);
            }}
          />
        )}
        {formState.errors.categoryId && <ErrorBanner message={t(formState.errors.categoryId.message ?? "Escolha a categoria")} />}
        {effectiveSlot && <p className="text-xs text-ink/60">{t("Posição no look:")}{" "}{t(SLOT_LABEL[effectiveSlot])}</p>}
      </section>

      <section aria-label={t("Cor")} className="glass flex flex-col gap-3 rounded-3xl bg-card p-5">
        <h2 className="text-base font-medium">{t("Cor principal")}</h2>
        {suggestedColor && (
          <p className="text-xs text-ink/60">{t("Sugerida pela foto:")}{" "}{suggestedColor}{t(". Toque em outra para corrigir.")}</p>
        )}
        <ChoiceGroup options={colors.data ?? []} value={v.primaryColorId} onChange={(id) => set("primaryColorId", id)} color />
      </section>

      <details ref={moreDetails} className="glass rounded-3xl bg-card p-5">
        <summary className="flex h-10 cursor-pointer items-center text-base font-medium">{t("Mais detalhes (opcional)")}</summary>
        <div className="mt-4 flex flex-col gap-5">
          <Field label={t("Nome")}>
            <input {...register("name")} className={INPUT_CLASS} placeholder={t("Ex.: Blusa de seda branca")} />
          </Field>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Posição no look")}</h3>
            <div className="flex flex-wrap gap-2">
              {SLOTS.map((s) => (
                <Chip
                  key={s}
                  active={effectiveSlot === s}
                  onClick={() => {
                    set("slot", s);
                    applySlotDefaults(s);
                  }}
                >
                  {t(SLOT_LABEL[s])}
                </Chip>
              ))}
            </div>
          </div>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Formalidade (1 pijama, 3 casual arrumado, 5 cerimônia)")}</h3>
            <Level value={v.formality} onChange={(n) => set("formality", n)} />
          </div>
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Faixa térmica (1 bem ventilada, 5 agasalho pesado)")}</h3>
            <Level value={v.thermalBand} onChange={(n) => set("thermalBand", n)} />
          </div>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Cor secundária")}</h3>
            <ChoiceGroup options={colors.data ?? []} value={v.secondaryColorId} onChange={(id) => set("secondaryColorId", id)} color />
          </div>
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Estampa")}</h3>
            <ChoiceGroup options={patterns.data ?? []} value={v.patternId} onChange={(id) => set("patternId", id)} />
          </div>
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Tecido")}</h3>
            <ChoiceGroup
              options={fabrics.data ?? []}
              value={v.fabricId}
              onChange={(id) => {
                set("fabricId", id);
                // the secondary one only exists alongside a different main fabric
                if (id === undefined || id === v.secondaryFabricId) set("secondaryFabricId", undefined);
              }}
            />
          </div>
          {v.fabricId !== undefined && (
            <div className="flex flex-col gap-2">
              <h3 className="text-sm text-ink/70">{t("Tecido secundário (opcional)")}</h3>
              <p className="text-xs text-ink/55">{t("Se a peça mistura tecidos, o de cima é o que tem em maior quantidade.")}</p>
              <ChoiceGroup
                options={(fabrics.data ?? []).filter((f) => f.id !== v.fabricId)}
                value={v.secondaryFabricId}
                onChange={(id) => set("secondaryFabricId", id)}
              />
            </div>
          )}
          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Comprimento da manga")}</h3>
            <ChoiceGroup options={sleeves.data ?? []} value={v.sleeveLengthId} onChange={(id) => set("sleeveLengthId", id)} />
            {effectiveSlot && SLOTS_WITHOUT_SLEEVE_OR_ALONE.includes(effectiveSlot) && (
              <p className="text-xs text-ink/60">{t("Esta peça não tem manga: ficou como “Não se enquadra”.")}</p>
            )}
          </div>

          <Field label={t("Comprimento da peça")}>
            <input {...register("pieceLength")} className={INPUT_CLASS} placeholder={t("Ex.: midi")} />
          </Field>
          <Field label={t("Marca")}>
            <input {...register("brand")} className={INPUT_CLASS} />
          </Field>

          <div className="flex flex-col gap-1 rounded-2xl bg-cream px-4 py-2">
            <label className={`flex min-h-12 items-center gap-3 ${v.aloneNotApplicable ? "opacity-45" : ""}`}>
              <input
                type="checkbox"
                checked={!!v.wornAlone}
                disabled={!!v.aloneNotApplicable}
                onChange={(e) => set("wornAlone", e.target.checked)}
                className="h-6 w-6 shrink-0 accent-wine"
              />
              <span className="text-base">{t("Pode ser usada sozinha (desmarque para regata, que pede terceira peça)")}</span>
            </label>
            <label className="flex min-h-12 items-center gap-3">
              <input
                type="checkbox"
                checked={!!v.aloneNotApplicable}
                onChange={(e) => {
                  set("aloneNotApplicable", e.target.checked);
                  if (e.target.checked) set("wornAlone", true);
                }}
                className="h-6 w-6 shrink-0 accent-wine"
              />
              <span className="text-base">{t("Não se aplica (calça, saia, calçado, bolsa, acessório)")}</span>
            </label>
          </div>

          <div className="flex flex-col gap-2">
            <h3 className="text-sm text-ink/70">{t("Etiquetas")}</h3>
            <div className="flex flex-wrap gap-2">
              {tags.data?.map((e) => {
                const isCurrent = !!v.tagIds?.includes(e.id);
                return (
                  <Chip
                    key={e.id}
                    active={isCurrent}
                    onClick={() =>
                      set(
                        "tagIds",
                        isCurrent ? (v.tagIds ?? []).filter((x) => x !== e.id) : [...(v.tagIds ?? []), e.id],
                      )
                    }
                  >
                    {e.name}
                  </Chip>
                );
              })}
            </div>
            <div className="flex gap-2">
              <input
                value={newTag}
                onChange={(e) => setNewTag(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === "Enter") {
                    e.preventDefault();
                    addTag();
                  }
                }}
                placeholder={t("Nova etiqueta (ex.: queridinha)")}
                className={INPUT_CLASS}
              />
              <Button variant="secondary" onClick={addTag}>
                <Plus />
                {t("Criar")}
              </Button>
            </div>
          </div>
        </div>
      </details>

      {error && <ErrorBanner message={error} />}

      {primaryColor && !editingItem && (
        <p className="text-xs text-ink/60">{t("Cor escolhida:")}{" "}{t(primaryColor.name)}</p>
      )}

      <div className="fade-above sticky bottom-(--bar) z-10 mt-4 after:absolute after:inset-x-0 after:top-full after:h-(--bar) after:bg-cream -mx-5 flex gap-2 bg-cream px-5 pb-3 pt-3">
        <Button type="submit" className="flex-1" disabled={save.isPending || uploadPhoto.isPending || processing}>
          <Check />
          {save.isPending ? t("Salvando…") : t("Salvar")}
        </Button>
        {!editingItem && (
          <Button
            variant="secondary"
            className="flex-1"
            disabled={save.isPending || uploadPhoto.isPending || processing}
            onClick={upload(true)}
          >
            <CopyPlus />
            {t("Salvar e outra")}
          </Button>
        )}
      </div>
    </form>
  );
}
