/**
 * RF-11: suggests the primary color from the photo, matching it to the user's palette. Correction is manual.
 */

type Rgb = [number, number, number];
type Lab = [number, number, number];

export function hexToRgb(hex: string): Rgb {
  const h = hex.replace("#", "");
  return [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)];
}

function rgbToLab([r, g, b]: Rgb): Lab {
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

export function labDistance(a: Rgb, b: Rgb): number {
  const [l1, a1, b1] = rgbToLab(a);
  const [l2, a2, b2] = rgbToLab(b);
  return Math.hypot(l1 - l2, a1 - a2, b1 - b2);
}

/** Nearest palette color (smallest distance in Lab). */
export function closestColor<T extends { hex?: string }>(rgb: Rgb, palette: T[]): T | null {
  let best: T | null = null;
  let lesser = Infinity;
  for (const color of palette) {
    if (!color.hex) continue;
    const d = labDistance(rgb, hexToRgb(color.hex));
    if (d < lesser) {
      lesser = d;
      best = color;
    }
  }
  return best;
}

/**
 * Dominant color: looks only at the middle of the photo (central 50%, where the clothing is), groups pixels into
 * buckets of 5 bits per channel and returns the average of the fullest one.
 */
export async function dominantColor(image: Blob): Promise<Rgb | null> {
  const bitmap = await createImageBitmap(image);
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

  const buckets = new Map<number, { n: number; r: number; g: number; b: number }>();
  for (let i = 0; i < data.length; i += 4) {
    if (data[i + 3] < 128) continue;
    const key = ((data[i] >> 3) << 10) | ((data[i + 1] >> 3) << 5) | (data[i + 2] >> 3);
    const bucket = buckets.get(key) ?? { n: 0, r: 0, g: 0, b: 0 };
    bucket.n++;
    bucket.r += data[i];
    bucket.g += data[i + 1];
    bucket.b += data[i + 2];
    buckets.set(key, bucket);
  }
  let top: { n: number; r: number; g: number; b: number } | null = null;
  for (const bucket of buckets.values()) {
    if (!top || bucket.n > top.n) top = bucket;
  }
  if (!top) return null;
  return [Math.round(top.r / top.n), Math.round(top.g / top.n), Math.round(top.b / top.n)];
}
