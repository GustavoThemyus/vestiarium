"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { Collage } from "@/components/collage";
import { HeartIcon } from "@/components/icons";
import { Button, ScreenHeader, Field, CARD_CLASS, INPUT_CLASS, Loading, Chip, ErrorBanner, Sheet, errorMessage } from "@/components/ui";
import { tomorrowIso, todayIso, plusDaysIso, LAST_SCHEDULE_DAY } from "@/lib/dates";
import { useSaveLook, useBookSchedule, useDeleteLook, useFavoriteLook, useLook, useOccasions, useLookUsage } from "@/lib/queries";

export default function LookDetail() {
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
        <ScreenHeader title="Look" backHref="/looks" />
        <div className="p-5">
          <ErrorBanner message={errorMessage(look.error)} />
        </div>
      </>
    );
  }
  const l = look.data;
  const allUsed = l.items.length > 0 && l.items.every((p) => !p.available);
  const occasionNames = l.occasionIds.map((oid) => occasions.data?.find((o) => o.id === oid)?.name).filter(Boolean);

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
        title={l.name ?? "Look"}
        backHref="/looks"
        action={
          <button
            type="button"
            aria-label={l.favorite ? "Tirar dos favoritos" : "Favoritar"}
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
            Este look perdeu peças porque elas foram excluídas. Edite para escolher outras e voltar a usá-lo.
          </div>
        )}

        <div className={`${CARD_CLASS} p-4`}>
          <div className="mx-auto max-w-[19rem]">
            <Collage items={l.items} labels />
          </div>
        </div>

        <div>
          <div className="flex items-start justify-between gap-3">
            <h2 className="title-serif text-[1.75rem]">{l.name ?? "Look sem nome"}</h2>
            {!l.incomplete && (
              <button
                type="button"
                onClick={() => {
                  setNewName(l.name ?? "");
                  setRenaming(true);
                }}
                className="mt-1.5 shrink-0 rounded-full border border-edge bg-card px-4 py-1.5 text-sm"
              >
                {l.name ? "Renomear" : "Dar nome"}
              </button>
            )}
          </div>
          <p className="mt-1 text-sm text-ink/55">{occasionNames.join(" · ") || `${l.items.length} peças`}</p>
        </div>

        {notice && (
          <p role="status" className="rounded-2xl bg-green-50 dark:bg-green-950/50 px-4 py-3 text-sm text-green-800 dark:text-green-200">
            {notice}
          </p>
        )}
        {error && <ErrorBanner message={error} />}

        <div className="flex flex-col gap-2">
          {allUsed ? (
            <Button
              variant="secondary"
              disabled={usage.isPending}
              onClick={() => run(() => usage.mutateAsync({ id: l.id, use: false }), "Peças liberadas.")}
            >
              Liberar as peças
            </Button>
          ) : (
            <Button
              disabled={usage.isPending || l.incomplete}
              onClick={() => run(() => usage.mutateAsync({ id: l.id, use: true }), "Peças marcadas como usadas.")}
            >
              Usei este look
            </Button>
          )}
          <div className="flex gap-2">
            <Button variant="secondary" className="flex-1" disabled={l.incomplete} onClick={() => setScheduling(true)}>
              Agendar
            </Button>
            <Link
              href={`/build?edit=${l.id}`}
              className="flex h-14 flex-1 items-center justify-center rounded-full border border-edge bg-card text-[15px] font-medium"
            >
              Editar
            </Link>
          </div>
        </div>

        {confirming ? (
          <div className="flex flex-col gap-3 rounded-3xl bg-red-50 dark:bg-red-950/50 p-4">
            <p className="text-sm">Excluir este look? As peças continuam no armário.</p>
            <div className="flex gap-2">
              <Button variant="secondary" className="flex-1" onClick={() => setConfirming(false)}>
                Manter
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
                Excluir
              </Button>
            </div>
          </div>
        ) : (
          <Button variant="danger" onClick={() => setConfirming(true)}>
            Excluir look
          </Button>
        )}
      </div>

      <Sheet open={renaming} onClose={() => setRenaming(false)} title="Nome do look">
        <div className="flex flex-col gap-5">
          <input
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            maxLength={120}
            aria-label="Nome do look"
            className={INPUT_CLASS}
            placeholder="Ex.: Reunião de segunda"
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
            {save.isPending ? "Salvando…" : "Salvar nome"}
          </Button>
        </div>
      </Sheet>

      <Sheet open={scheduling} onClose={() => setScheduling(false)} title="Agendar look">
        <div className="flex flex-col gap-5">
          <div className="flex gap-2">
            <Chip active={date === todayIso()} onClick={() => setDate(todayIso())}>
              Hoje
            </Chip>
            <Chip active={date === tomorrowIso()} onClick={() => setDate(tomorrowIso())}>
              Amanhã
            </Chip>
          </div>
          <Field label="Data">
            <input type="date" min={todayIso()} max={plusDaysIso(LAST_SCHEDULE_DAY)} value={date} onChange={(e) => setDate(e.target.value)} className={INPUT_CLASS} />
          </Field>
          <p className="text-xs text-ink/55">Agendar não deixa as peças indisponíveis hoje: elas só contam no dia escolhido.</p>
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
            {book.isPending ? "Agendando…" : "Agendar"}
          </Button>
        </div>
      </Sheet>
    </>
  );
}
