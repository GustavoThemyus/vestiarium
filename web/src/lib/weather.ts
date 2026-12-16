/**
 * RF-25 (opcional): previsão do dia pelo Open-Meteo (gratuito, sem chave), consultada direto do navegador.
 * Só roda quando ela liga "Considerar o clima". A posição é arredondada para ~11 km antes de sair do aparelho,
 * e nada disso passa pelo nosso servidor: ele só recebe a máxima e a mínima.
 */
export interface Forecast {
  maxTemp: number;
  minTemp: number;
}

function position(): Promise<GeolocationPosition> {
  return new Promise((resolve, reject) => {
    if (!("geolocation" in navigator)) {
      reject(new Error("Este aparelho não informa a localização."));
      return;
    }
    navigator.geolocation.getCurrentPosition(resolve, () => reject(new Error("Sem permissão de localização.")), {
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
  if (!res.ok) throw new Error("O serviço de previsão não respondeu.");
  const values = (await res.json()) as { daily?: { temperature_2m_max?: number[]; temperature_2m_min?: number[] } };
  const maxTemp = values.daily?.temperature_2m_max?.[0];
  const minTemp = values.daily?.temperature_2m_min?.[0];
  if (typeof maxTemp !== "number" || typeof minTemp !== "number") throw new Error("Previsão indisponível agora.");
  return { maxTemp, minTemp };
}
