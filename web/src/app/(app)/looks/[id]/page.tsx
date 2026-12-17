"use client";

import { CalendarCheck, CalendarPlus, Check, LoaderCircle, Pencil, RotateCcw, Shirt, Sparkles, Trash2, Undo2 } from "lucide-react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { Collage } from "@/components/collage";
import { HeartIcon } from "@/components/icons";
import { Button, ScreenHeader, Field, CARD_CLASS, INPUT_CLASS, Loading, Chip, ErrorBanner, Sheet, errorMessage } from "@/components/ui";
import { tomorrowIso, todayIso, plusDaysIso, LAST_SCHEDULE_DAY } from "@/lib/dates";
import { useSaveLook, useBookSchedule, useDeleteLook, useFavoriteLook, useLook, useOccasions, useLookUsage } from "@/lib/queries";
import { useT } from "@/lib/i18n";
import { TasteLink } from "@/components/taste-link";
import { useAssistantActive, useLookTip } from "@/lib/assistant";

export default function LookDetail() {
  const t = useT();
  const { id } = useParams<{ id: string }>();
  const lookId = Number(id);
  const router = useRouter();
  const look = useLook(lookId);
  const occasions = useOccasions(true);
  const markFavorite = useFavoriteLook();
  const usage = useLookUsage();
  const remove = useDeleteLook();
  const book = useBookSchedule();
  const save = useSaveLook();
  const assistantOn = useAssistantActive();
  const tip = useLookTip();
  const [renaming, setRenaming] = useState(false);
  const [newName, setNewName] = useState("");
  const [scheduling, setScheduling] = useState(false);
  const [date, setDate] = useState(tomorrowIso());
  const [confirming, setConfirming] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  if (look.isPending) return <Loading type="screen" />;
  if (look.isError || !look.data) {
    return (
      <>
        <ScreenHeader title={t("Look")} backHref="/looks" />
        <div className="p-5">
          <ErrorBanner message={errorMessage(look.error)} />
        </div>
      </>
    );
  }
  const l = look.data;
  const allUsed = l.items.length > 0 && l.items.every((p) => !p.available);
  const occasionNames = l.occasionIds.map((oid) => occasions.data?.find((o) => o.id === oid)?.name).filter(Boolean).map((n) => t(n!));

  async function run(action: () => Promise<unknown>, success?: string) {
    setError(null);
    setNotice(null);
    try {
      await action();
      if (success) setNotice(success);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <>
      <ScreenHeader
        title={l.name ?? t("Look")}
        backHref="/looks"
        action={
          <button
            type="button"
            aria-label={l.favorite ? t("Tirar dos favoritos") : t("Favoritar")}
            aria-pressed={l.favorite}
            onClick={() => run(() => markFavorite.mutateAsync({ id: l.id, favorite: !l.favorite }))}
            className="flex h-11 w-11 items-center justify-center rounded-full bg-card text-wine"
          >
            <HeartIcon filled={l.favorite} width={22} height={22} />
          </button>
        }
      />
      <div className="flex flex-col gap-5 px-5 py-2">
        {l.incomplete && (
          <div role="alert" className="rounded-3xl bg-red-50 dark:bg-red-950/50 p-4 text-sm">
            {t("Este look perdeu peças porque elas foram excluídas. Edite para escolher outras e voltar a usá-lo.")}
          </div>
        )}

        <div className={`${CARD_CLASS} p-4`}>
          <div className="mx-auto max-w-[19rem]">
            <Collage items={l.items} labels />
          </div>
        </div>

        <div>
          <div className="flex items-start justify-between gap-3">
            <h2 className="title-serif text-[1.75rem]">{l.name ?? t("Look sem nome")}</h2>
            {!l.incomplete && (
              <button
                type="button"
                onClick={() => {
                  setNewName(l.name ?? "");
                  setRenaming(true);
                }}
                className="mt-1.5 flex shrink-0 items-center gap-1.5 rounded-full border border-edge bg-card px-4 py-1.5 text-sm"
              >
                <Pencil size={14} />
                {l.name ? t("Renomear") : t("Dar nome")}
              </button>
            )}
          </div>
          <p className="mt-1 text-sm text-ink/55">{occasionNames.join(" · ") || t("{0} peças", l.items.length)}</p>
        </div>

        {notice && (
          <p role="status" className="rounded-2xl bg-green-50 dark:bg-green-950/50 px-4 py-3 text-sm text-green-800 dark:text-green-200">
            {notice}
          </p>
        )}
        {error && <ErrorBanner message={error} />}

        {assistantOn && !l.incomplete && (
          <div className="flex flex-col gap-2">
            {tip.data?.tip && <p className={`${CARD_CLASS} p-4 text-sm`}>{tip.data.tip}</p>}
            {tip.isError && <ErrorBanner message={errorMessage(tip.error)} />}
            <Button variant="secondary" disabled={tip.isPending} onClick={() => tip.mutate(l.id)}>
              {tip.isPending ? <LoaderCircle className="animate-spin" /> : <Sparkles />}
              {tip.isPending ? t("Pensando…") : t("Dica da IA")}
            </Button>
            <TasteLink />
          </div>
        )}

        <div className="flex flex-col gap-2">
          {allUsed ? (
            <Button
              variant="secondary"
              disabled={usage.isPending}
              onClick={() => run(() => usage.mutateAsync({ id: l.id, use: false }), t("Peças liberadas."))}
            >
              <RotateCcw />
              {t("Liberar as peças")}
            </Button>
          ) : (
            <Button
              disabled={usage.isPending || l.incomplete}
              onClick={() => run(() => usage.mutateAsync({ id: l.id, use: true }), t("Peças marcadas como usadas."))}
            >
              <Shirt />
              {t("Usei este look")}
            </Button>
          )}
          <div className="flex gap-2">
            <Button variant="secondary" className="flex-1" disabled={l.incomplete} onClick={() => setScheduling(true)}>
              <CalendarPlus />
              {t("Agendar")}
            </Button>
            <Link
              href={`/build?edit=${l.id}`}
              className="flex h-14 flex-1 items-center justify-center gap-2 rounded-full border border-edge bg-card text-[15px] font-medium"
            >
              <Pencil size={20} />
              {t("Editar")}
            </Link>
          </div>
        </div>

        {confirming ? (
          <div className="flex flex-col gap-3 rounded-3xl bg-red-50 dark:bg-red-950/50 p-4">
            <p className="text-sm">{t("Excluir este look? As peças continuam no armário.")}</p>
            <div className="flex gap-2">
              <Button variant="secondary" className="flex-1" onClick={() => setConfirming(false)}>
                <Undo2 />
                {t("Manter")}
              </Button>
              <Button
                variant="danger"
                className="flex-1"
                disabled={remove.isPending}
                onClick={() =>
                  run(async () => {
                    await remove.mutateAsync(l.id);
                    router.replace("/looks");
                  })
                }
              >
                <Trash2 />
                {t("Excluir")}
              </Button>
            </div>
          </div>
        ) : (
          <Button variant="danger" onClick={() => setConfirming(true)}>
            <Trash2 />
            {t("Excluir look")}
          </Button>
        )}
      </div>

      <Sheet open={renaming} onClose={() => setRenaming(false)} title={t("Nome do look")}>
        <div className="flex flex-col gap-5">
          <input
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            maxLength={120}
            aria-label={t("Nome do look")}
            className={INPUT_CLASS}
            placeholder={t("Ex.: Reunião de segunda")}
          />
          <Button
            disabled={save.isPending}
            onClick={() =>
              run(async () => {
                await save.mutateAsync({
                  id: l.id,
                  body: { name: newName.trim() || undefined, occasionIds: l.occasionIds, pieceIds: l.items.map((i) => i.id) },
                });
                setRenaming(false);
              })
            }
          >
            <Check />
            {save.isPending ? t("Salvando…") : t("Salvar nome")}
          </Button>
        </div>
      </Sheet>

      <Sheet open={scheduling} onClose={() => setScheduling(false)} title={t("Agendar look")}>
        <div className="flex flex-col gap-5">
          <div className="flex gap-2">
            <Chip active={date === todayIso()} onClick={() => setDate(todayIso())}>
              {t("Hoje")}
            </Chip>
            <Chip active={date === tomorrowIso()} onClick={() => setDate(tomorrowIso())}>
              {t("Amanhã")}
            </Chip>
          </div>
          <Field label={t("Data")}>
            <input type="date" min={todayIso()} max={plusDaysIso(LAST_SCHEDULE_DAY)} value={date} onChange={(e) => setDate(e.target.value)} className={INPUT_CLASS} />
          </Field>
          <p className="text-xs text-ink/55">{t("Agendar não deixa as peças indisponíveis hoje: elas só contam no dia escolhido.")}</p>
          <Button
            disabled={book.isPending || !date}
            onClick={() =>
              run(async () => {
                await book.mutateAsync({ date, lookId: l.id });
                setScheduling(false);
                router.push("/schedule");
              })
            }
          >
            <CalendarCheck />
            {book.isPending ? t("Agendando…") : t("Agendar")}
          </Button>
        </div>
      </Sheet>
    </>
  );
}
