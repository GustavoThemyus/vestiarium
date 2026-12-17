"use client";

import { BellRing, CalendarCheck, CloudSun, Layers, LoaderCircle, Plus, Sparkles, X } from "lucide-react";
import { useState } from "react";
import { Collage } from "@/components/collage";
import { CloseIcon } from "@/components/icons";
import { Button, ScreenHeader, CARD_CLASS, Loading, ErrorBanner, Sheet, EmptyState, Toggle, errorMessage } from "@/components/ui";
import { useForecast, useWeatherPref, type Forecast } from "@/lib/weather";
import { dayLabel } from "@/lib/dates";
import { useSchedule, useBookSchedule, useLooks, useOccasions, useUnschedule } from "@/lib/queries";
import type { ScheduleDay } from "@/lib/types";
import Link from "next/link";
import { useLang, useT } from "@/lib/i18n";
import { TasteLink } from "@/components/taste-link";
import { useAssistantActive, usePickDay, useWeekReminders } from "@/lib/assistant";

function Day({ day, forecast, onChoose }: { day: ScheduleDay; forecast?: Forecast; onChoose: () => void }) {
  const t = useT();
  const removeItem = useUnschedule();
  const occasions = useOccasions(true);
  const lang = useLang();
  const { main, secondary } = dayLabel(day.date, lang);
  const names = day.occasionIds.map((id) => occasions.data?.find((o) => o.id === id)?.name).filter(Boolean).map((n) => t(n!));
  const usedOnes = day.look?.items.filter((p) => !p.available).length ?? 0;

  return (
    <li className={`${CARD_CLASS} flex items-center gap-4 p-3 pr-4`}>
      <div className="w-[4.5rem] shrink-0 pl-2">
        <p className="title-serif text-xl leading-tight">{main}</p>
        <p className="text-xs text-ink/55">{secondary}</p>
        {forecast && (
          <p className="mt-1 flex items-center gap-1 text-xs text-ink/65">
            <CloudSun size={13} aria-hidden />
            {Math.round(forecast.minTemp)}–{Math.round(forecast.maxTemp)}°
          </p>
        )}
      </div>
      {day.look ? (
        <>
          <Link href={`/looks/${day.look.id}`} className="flex min-w-0 flex-1 items-center gap-3">
            <div className="w-[4.5rem] shrink-0 rounded-2xl bg-cream p-1.5">
              <Collage items={day.look.items} />
            </div>
            <span className="min-w-0">
              <span className="line-clamp-2 text-sm font-medium">{day.look.name ?? t("Look sem nome")}</span>
              <span className="block truncate text-xs text-ink/55">{names.join(" · ") || t("{0} peças", day.look.items.length)}</span>
              {usedOnes > 0 && <span className="block text-xs text-wine">{usedOnes === 1 ? t("1 peça em uso agora") : t("{0} peças em uso agora", usedOnes)}</span>}
            </span>
          </Link>
          <button
            type="button"
            aria-label={t("Tirar o look de {0}", main)}
            disabled={removeItem.isPending}
            onClick={() => removeItem.mutate(day.date)}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-cream"
          >
            <CloseIcon width={18} height={18} />
          </button>
        </>
      ) : (
        <button type="button" onClick={onChoose} className="flex h-16 flex-1 items-center justify-center gap-2 rounded-2xl border border-dashed border-edge text-sm text-ink/60">
          <Plus size={18} />
          {t("Dia livre · escolher look")}
        </button>
      )}
    </li>
  );
}

export default function Schedule() {
  const t = useT();
  const schedule = useSchedule();
  const looks = useLooks();
  const book = useBookSchedule();
  const [picking, setPicking] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function choose(lookId: number) {
    if (!picking) return;
    setError(null);
    try {
      await book.mutateAsync({ date: picking, lookId });
      setPicking(null);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const assistantOn = useAssistantActive();
  const pickDay = usePickDay();
  const reminders = useWeekReminders();
  const [useWeather, setUseWeather] = useWeatherPref();
  const forecast = useForecast(useWeather);
  const forecastDays = forecast.data;
  const picked = looks.data?.find((l) => l.id === pickDay.data?.lookId);

  function openPicker(date: string | null) {
    setError(null);
    pickDay.reset();
    setPicking(date);
  }

  const validOnes = looks.data?.filter((l) => !l.incomplete) ?? [];

  return (
    <>
      <ScreenHeader title={t("Agenda")} />
      <div className="flex flex-col gap-3 px-5 py-2">
        <p className="px-1 text-xs text-ink/55">{t("Próximos 30 dias. Agendar não deixa as peças indisponíveis hoje.")}</p>
        <div className="flex items-center justify-between gap-3 px-1">
          <span className="flex items-center gap-2 text-sm">
            <CloudSun size={18} aria-hidden />
            {t("Mostrar a previsão do tempo")}
          </span>
          <Toggle enabledOn={useWeather} onChange={setUseWeather} label={t("Mostrar a previsão do tempo")} />
        </div>
        {useWeather && forecast.isError && <ErrorBanner message={errorMessage(forecast.error)} />}
        {useWeather && forecast.isFetching && <p className="px-1 text-xs text-ink/55">{t("Buscando a previsão…")}</p>}
        {error && !picking && <ErrorBanner message={error} />}
        {assistantOn && (
          <div className="flex flex-col gap-2">
            {reminders.data && (
              <ul className={`${CARD_CLASS} flex list-disc flex-col gap-2 py-4 pl-9 pr-4 text-sm`}>
                {reminders.data.reminders.map((r) => (
                  <li key={r}>{r}</li>
                ))}
              </ul>
            )}
            {reminders.isError && <ErrorBanner message={errorMessage(reminders.error)} />}
            <Button variant="secondary" disabled={reminders.isPending} onClick={() => reminders.mutate(forecastDays)}>
              {reminders.isPending ? <LoaderCircle className="animate-spin" /> : <BellRing />}
              {reminders.isPending ? t("Pensando…") : t("Lembretes da semana (IA)")}
            </Button>
          </div>
        )}
        {schedule.isPending ? (
          <Loading />
        ) : schedule.isError ? (
          <ErrorBanner message={errorMessage(schedule.error)} />
        ) : (
          <ul className="flex flex-col gap-3">
            {schedule.data.map((d) => (
              <Day key={d.date} day={d} forecast={useWeather ? forecastDays?.[d.date] : undefined} onChoose={() => openPicker(d.date)} />
            ))}
          </ul>
        )}
      </div>

      <Sheet open={!!picking} onClose={() => openPicker(null)} title={t("Escolher look")}>
        <div className="flex flex-col gap-3">
          {error && <ErrorBanner message={error} />}
          {looks.isPending ? (
            <Loading />
          ) : validOnes.length === 0 ? (
            <EmptyState title={t("Nenhum look salvo")} text={t("Monte e salve um look para poder agendá-lo.")}>
              <Link href="/build" className="mt-2 flex h-12 items-center gap-2 rounded-full bg-wine px-6 text-sm font-medium text-on-wine">
                <Layers size={18} />
                {t("Montar um look")}
              </Link>
            </EmptyState>
          ) : (
            <ul className="flex flex-col gap-2">
              {assistantOn && (
                <li className="flex flex-col gap-2">
                  <Button disabled={pickDay.isPending} onClick={() => picking && pickDay.mutate({ date: picking, forecast: forecastDays?.[picking] })}>
                    {pickDay.isPending ? <LoaderCircle className="animate-spin" /> : <Sparkles />}
                    {pickDay.isPending ? t("Pensando…") : t("Deixar a IA escolher")}
                  </Button>
                  <TasteLink />
                  {pickDay.isError && <ErrorBanner message={errorMessage(pickDay.error)} />}
                  {picked && (
                    <div className={`${CARD_CLASS} flex flex-col gap-3 p-3`}>
                      <div className="flex items-center gap-3">
                        <div className="w-16 shrink-0 rounded-2xl bg-cream p-1">
                          <Collage items={picked.items} />
                        </div>
                        <span className="min-w-0 text-sm">
                          <span className="block truncate font-medium">{picked.name ?? t("Look sem nome")}</span>
                          <span className="block text-xs text-ink/60">{pickDay.data?.reason}</span>
                        </span>
                      </div>
                      <Button variant="secondary" disabled={book.isPending} onClick={() => choose(picked.id)}>
                        <CalendarCheck />
                        {t("Agendar este")}
                      </Button>
                    </div>
                  )}
                </li>
              )}
              {validOnes.map((l) => (
                <li key={l.id}>
                  <button
                    type="button"
                    disabled={book.isPending}
                    onClick={() => choose(l.id)}
                    className="glass flex w-full items-center gap-3 rounded-3xl bg-card p-3 text-left disabled:opacity-60"
                  >
                    <div className="w-16 shrink-0 rounded-2xl bg-cream p-1">
                      <Collage items={l.items} />
                    </div>
                    <span className="min-w-0 truncate text-sm font-medium">{l.name ?? t("Look sem nome")}</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
          <Button variant="secondary" onClick={() => openPicker(null)}>
            <X />
            {t("Cancelar")}
          </Button>
        </div>
      </Sheet>
    </>
  );
}
