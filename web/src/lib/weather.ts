import { useQuery } from "@tanstack/react-query";
import { useSyncExternalStore } from "react";
import { tr } from "./i18n";

/**
 * RF-25 (optional): the day's forecast from Open-Meteo (free, no key), fetched straight from the browser. Only
 * runs when "Considerar o clima" is on. The position is rounded to about 11 km before leaving the device, and
 * none of it goes through our server: it only receives the high and the low.
 */
export interface Forecast {
  maxTemp: number;
  minTemp: number;
}

function position(): Promise<GeolocationPosition> {
  return new Promise((resolve, reject) => {
    if (!("geolocation" in navigator)) {
      reject(new Error(tr("Este aparelho não informa a localização.")));
      return;
    }
    navigator.geolocation.getCurrentPosition(resolve, () => reject(new Error(tr("Sem permissão de localização."))), {
      timeout: 10000,
      maximumAge: 60 * 60 * 1000,
    });
  });
}

export async function todayForecast(): Promise<Forecast> {
  const { coords } = await position();
  const url =
    "https://api.open-meteo.com/v1/forecast" +
    `?latitude=${coords.latitude.toFixed(1)}&longitude=${coords.longitude.toFixed(1)}` +
    "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1";
  const res = await fetch(url);
  if (!res.ok) throw new Error(tr("O serviço de previsão não respondeu."));
  const values = (await res.json()) as { daily?: { temperature_2m_max?: number[]; temperature_2m_min?: number[] } };
  const maxTemp = values.daily?.temperature_2m_max?.[0];
  const minTemp = values.daily?.temperature_2m_min?.[0];
  if (typeof maxTemp !== "number" || typeof minTemp !== "number") throw new Error(tr("Previsão indisponível agora."));
  return { maxTemp, minTemp };
}

/** Forecast of the next days by "yyyy-MM-dd", for the schedule (the service gives up to 16 days). */
export async function forecastDays(days = 14): Promise<Record<string, Forecast>> {
  const { coords } = await position();
  const url =
    "https://api.open-meteo.com/v1/forecast" +
    `?latitude=${coords.latitude.toFixed(1)}&longitude=${coords.longitude.toFixed(1)}` +
    `&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=${days}`;
  const res = await fetch(url);
  if (!res.ok) throw new Error(tr("O serviço de previsão não respondeu."));
  const v = (await res.json()) as { daily?: { time?: string[]; temperature_2m_max?: number[]; temperature_2m_min?: number[] } };
  const out: Record<string, Forecast> = {};
  v.daily?.time?.forEach((date, i) => {
    const maxTemp = v.daily?.temperature_2m_max?.[i];
    const minTemp = v.daily?.temperature_2m_min?.[i];
    if (typeof maxTemp === "number" && typeof minTemp === "number") out[date] = { maxTemp, minTemp };
  });
  if (Object.keys(out).length === 0) throw new Error(tr("Previsão indisponível agora."));
  return out;
}

/** The forecast of the next days; it only asks for the location while `enabled` is on. */
export function useForecast(enabled: boolean) {
  return useQuery({ queryKey: ["forecast-days"], queryFn: () => forecastDays(), enabled, staleTime: 30 * 60_000, retry: false });
}

const WEATHER_KEY = "vestiarium.clima";
const WEATHER_EVENT = "vestiarium:clima";

function subscribe(notice: () => void) {
  window.addEventListener(WEATHER_EVENT, notice);
  window.addEventListener("storage", notice);
  return () => {
    window.removeEventListener(WEATHER_EVENT, notice);
    window.removeEventListener("storage", notice);
  };
}

/** "Use the weather" stays on the device, so the person does not have to turn it on every time. */
export function useWeatherPref(): [boolean, (on: boolean) => void] {
  const on = useSyncExternalStore(
    subscribe,
    () => {
      try {
        return localStorage.getItem(WEATHER_KEY) === "1";
      } catch {
        return false;
      }
    },
    () => false,
  );
  const set = (value: boolean) => {
    try {
      localStorage.setItem(WEATHER_KEY, value ? "1" : "0");
    } catch {
      /* private mode: applies only to this visit */
    }
    window.dispatchEvent(new Event(WEATHER_EVENT));
  };
  return [on, set];
}
