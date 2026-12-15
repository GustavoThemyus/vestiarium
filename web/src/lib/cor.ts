/** RF-11: sugere a cor primaria a partir da foto, aproximando da paleta dela. A correcao e manual. */

type Rgb = [number, number, number];
type Lab = [number, number, number];

export function hexParaRgb(hex: string): Rgb {
  const h = hex.replace("#", "");
  return [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)];
}

function rgbParaLab([r, g, b]: Rgb): Lab {
  const lin = (c: number) => {
    const v = c / 255;
    return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
  };
  const [lr, lg, lb] = [lin(r), lin(g), lin(b)];
  const x = (lr * 0.4124 + lg * 0.3576 + lb * 0.1805) / 0.95047;
  const y = lr * 0.2126 + lg * 0.7152 + lb * 0.0722;
  const z = (lr * 0.0193 + lg * 0.1192 + lb * 0.9505) / 1.08883;
  const f = (t: number) => (t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116);
  const [fx, fy, fz] = [f(x), f(y), f(z)];
  return [116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)];
}

export function distanciaLab(a: Rgb, b: Rgb): number {
  const [l1, a1, b1] = rgbParaLab(a);
  const [l2, a2, b2] = rgbParaLab(b);
  return Math.hypot(l1 - l2, a1 - a2, b1 - b2);
}

/** Cor da paleta mais proxima (menor distancia em Lab). */
export function corMaisProxima<T extends { hex?: string }>(rgb: Rgb, paleta: T[]): T | null {
  let melhor: T | null = null;
  let menor = Infinity;
  for (const cor of paleta) {
    if (!cor.hex) continue;
    const d = distanciaLab(rgb, hexParaRgb(cor.hex));
    if (d < menor) {
      menor = d;
      melhor = cor;
    }
  }
  return melhor;
}

/**
 * Cor dominante: olha so o miolo da foto (50% central, onde fica a roupa), agrupa os pixels em baldes
 * de 5 bits por canal e devolve a media do balde mais cheio.
 */
export async function corDominante(imagem: Blob): Promise<Rgb | null> {
  const bitmap = await createImageBitmap(imagem);
  const lado = 64;
  const canvas = document.createElement("canvas");
  canvas.width = lado;
  canvas.height = lado;
  const ctx = canvas.getContext("2d", { willReadFrequently: true });
  if (!ctx) return null;
  const sw = bitmap.width * 0.5;
  const sh = bitmap.height * 0.5;
  ctx.drawImage(bitmap, bitmap.width * 0.25, bitmap.height * 0.25, sw, sh, 0, 0, lado, lado);
  bitmap.close();
  const { data } = ctx.getImageData(0, 0, lado, lado);

  const baldes = new Map<number, { n: number; r: number; g: number; b: number }>();
  for (let i = 0; i < data.length; i += 4) {
    if (data[i + 3] < 128) continue;
    const chave = ((data[i] >> 3) << 10) | ((data[i + 1] >> 3) << 5) | (data[i + 2] >> 3);
    const balde = baldes.get(chave) ?? { n: 0, r: 0, g: 0, b: 0 };
    balde.n++;
    balde.r += data[i];
    balde.g += data[i + 1];
    balde.b += data[i + 2];
    baldes.set(chave, balde);
  }
  let topo: { n: number; r: number; g: number; b: number } | null = null;
  for (const balde of baldes.values()) {
    if (!topo || balde.n > topo.n) topo = balde;
  }
  if (!topo) return null;
  return [Math.round(topo.r / topo.n), Math.round(topo.g / topo.n), Math.round(topo.b / topo.n)];
}
