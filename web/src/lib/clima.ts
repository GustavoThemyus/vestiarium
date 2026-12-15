/**
 * RF-25 (opcional): previsão do dia pelo Open-Meteo (gratuito, sem chave), consultada direto do navegador.
 * Só roda quando ela liga "Considerar o clima". A posição é arredondada para ~11 km antes de sair do aparelho,
 * e nada disso passa pelo nosso servidor: ele só recebe a máxima e a mínima.
 */
export interface Previsao {
  maxima: number;
  minima: number;
}

function posicao(): Promise<GeolocationPosition> {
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

export async function previsaoDeHoje(): Promise<Previsao> {
  const { coords } = await posicao();
  const url =
    "https://api.open-meteo.com/v1/forecast" +
    `?latitude=${coords.latitude.toFixed(1)}&longitude=${coords.longitude.toFixed(1)}` +
    "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1";
  const res = await fetch(url);
  if (!res.ok) throw new Error("O serviço de previsão não respondeu.");
  const dados = (await res.json()) as { daily?: { temperature_2m_max?: number[]; temperature_2m_min?: number[] } };
  const maxima = dados.daily?.temperature_2m_max?.[0];
  const minima = dados.daily?.temperature_2m_min?.[0];
  if (typeof maxima !== "number" || typeof minima !== "number") throw new Error("Previsão indisponível agora.");
  return { maxima, minima };
}
