import imageCompression from "browser-image-compression";

export const PHOTO_LIMIT_KB = 300; // RNF-04

/**
 * Recorte quadrado central (risco 3: foto de roupa na cama fica feia na colagem) e compressao no
 * navegador, antes de qualquer upload. Devolve um JPEG de no maximo 300 KB.
 */
export async function preparePhoto(file: File): Promise<Blob> {
  const bitmap = await createImageBitmap(file);
  const lado = Math.min(bitmap.width, bitmap.height);
  const target = Math.min(lado, 1024);
  const canvas = document.createElement("canvas");
  canvas.width = target;
  canvas.height = target;
  const ctx = canvas.getContext("2d");
  if (!ctx) throw new Error("Seu navegador não conseguiu processar a foto");
  ctx.drawImage(bitmap, (bitmap.width - lado) / 2, (bitmap.height - lado) / 2, lado, lado, 0, 0, target, target);
  bitmap.close();

  const square = await new Promise<Blob>((ok, failure) =>
    canvas.toBlob((b) => (b ? ok(b) : failure(new Error("Falha ao recortar a foto"))), "image/jpeg", 0.9),
  );
  const compressed = await imageCompression(new File([square], "peca.jpg", { type: "image/jpeg" }), {
    maxSizeMB: PHOTO_LIMIT_KB / 1024,
    maxWidthOrHeight: 1024,
    useWebWorker: true,
    fileType: "image/jpeg",
  });
  return compressed;
}

/* ---------------------------------------------------------------------------------------------------------------
 * Foto padronizada: a peça recortada do fundo, centralizada numa moldura fixa de 4:5, sobre branco com sombra suave.
 * Tudo no navegador (a foto não sai do aparelho) e sem modelo de IA: parte do princípio de que o fundo é liso
 * (cama, chão, parede). Se não conseguir separar a peça, devolve null e o app fica com a foto original.
 * ------------------------------------------------------------------------------------------------------------- */

export const FRAME_WIDTH = 800;
export const FRAME_HEIGHT = 1000; // 4:5
const USABLE_AREA = { width: 0.8, height: 0.74 }; // a peça ocupa no máximo isso da moldura
const MASK_SIDE = 640;
const CUTOUT_SIDE = 1400;

type Mask = { values: Uint8Array; width: number; height: number };

function luma(r: number, g: number, b: number) {
  return 0.299 * r + 0.587 * g + 0.114 * b;
}

/** Distância entre duas cores dando menos peso ao shimmer: sombra e dobra não são "outra cor". */
function distance(r1: number, g1: number, b1: number, r2: number, g2: number, b2: number) {
  const y1 = luma(r1, g1, b1);
  const y2 = luma(r2, g2, b2);
  const dy = y1 - y2;
  const dcb = (b1 - y1) * 0.564 - (b2 - y2) * 0.564;
  const dcr = (r1 - y1) * 0.713 - (r2 - y2) * 0.713;
  return Math.sqrt(0.35 * dy * dy + dcb * dcb + dcr * dcr);
}

function median(v: number[]) {
  const o = [...v].sort((a, b) => a - b);
  return o[Math.floor(o.length / 2)] ?? 0;
}

/**
 * Cresce o fundo a partir das bordas da foto e chama de peça tudo o que o fundo não alcançou.
 * Dois limites: o passo entre pixels vizinhos (acompanha degradê e luz) e a distância até a cor mediana da borda
 * (impede que o fundo "escorra" por dentro da peça).
 */
export function segmentPiece(rgba: Uint8ClampedArray, width: number, height: number): Mask | null {
  const n = width * height;
  const px = (i: number, c: number) => rgba[i * 4 + c];
  // cor do fundo: mediana de uma moldura de 3% nas bordas
  const margin = Math.max(2, Math.round(Math.min(width, height) * 0.03));
  const rs: number[] = [];
  const gs: number[] = [];
  const bs: number[] = [];
  for (let y = 0; y < height; y += 2) {
    for (let x = 0; x < width; x += 2) {
      if (x < margin || y < margin || x >= width - margin || y >= height - margin) {
        const i = y * width + x;
        rs.push(px(i, 0));
        gs.push(px(i, 1));
        bs.push(px(i, 2));
      }
    }
  }
  const [br, bg, bb] = [median(rs), median(gs), median(bs)];
  const STEP = 7;
  const GLOBAL = 30;

  const backdrop = new Uint8Array(n);
  const queue = new Int32Array(n);
  let startPoint = 0;
  let end = 0;
  const seedFill = (i: number) => {
    if (backdrop[i]) return;
    if (distance(px(i, 0), px(i, 1), px(i, 2), br, bg, bb) > GLOBAL) return;
    backdrop[i] = 1;
    queue[end++] = i;
  };
  for (let x = 0; x < width; x++) {
    seedFill(x);
    seedFill((height - 1) * width + x);
  }
  for (let y = 0; y < height; y++) {
    seedFill(y * width);
    seedFill(y * width + width - 1);
  }
  while (startPoint < end) {
    const i = queue[startPoint++];
    const x = i % width;
    const y = (i - x) / width;
    const r = px(i, 0);
    const g = px(i, 1);
    const b = px(i, 2);
    const neighbors = [x > 0 ? i - 1 : -1, x < width - 1 ? i + 1 : -1, y > 0 ? i - width : -1, y < height - 1 ? i + width : -1];
    for (const j of neighbors) {
      if (j < 0 || backdrop[j]) continue;
      const r2 = px(j, 0);
      const g2 = px(j, 1);
      const b2 = px(j, 2);
      if (distance(r, g, b, r2, g2, b2) <= STEP && distance(r2, g2, b2, br, bg, bb) <= GLOBAL) {
        backdrop[j] = 1;
        queue[end++] = j;
      }
    }
  }

  // peça = o que sobrou; fica só o maior pedaço contínuo (tira sujeira e objetos soltos)
  const piece = new Uint8Array(n);
  for (let i = 0; i < n; i++) piece[i] = backdrop[i] ? 0 : 1;
  const label = new Int32Array(n);
  let bestSize = 0;
  let current = 0;
  for (let s = 0; s < n; s++) {
    if (!piece[s] || label[s]) continue;
    current++;
    let len = 0;
    let a = 0;
    let z = 0;
    queue[z++] = s;
    label[s] = current;
    while (a < z) {
      const i = queue[a++];
      len++;
      const x = i % width;
      const viz = [x > 0 ? i - 1 : -1, x < width - 1 ? i + 1 : -1, i >= width ? i - width : -1, i < n - width ? i + width : -1];
      for (const j of viz) {
        if (j >= 0 && piece[j] && !label[j]) {
          label[j] = current;
          queue[z++] = j;
        }
      }
    }
    if (len > bestSize) bestSize = len;
  }
  const ratio = bestSize / n;
  // sem peça visível, ou o "fundo" não chegou a lugar nenhum (peça da cor do fundo, fundo cheio de coisa): desiste
  if (ratio < 0.04 || ratio > 0.88) return null;
  // guarda todo pedaço relevante (par de sapatos, brincos, peça em duas partes) e não só o maior
  const sizes = new Int32Array(current + 1);
  for (let i = 0; i < n; i++) sizes[label[i]]++;
  let output: Uint8Array = new Uint8Array(n);
  for (let i = 0; i < n; i++) output[i] = label[i] && sizes[label[i]] >= bestSize * 0.12 ? 255 : 0;
  // fecha frestas pequenas (peça com fio ou costura da cor do fundo) e tira o contorno de 1px que ainda é fundo
  const r = Math.max(2, Math.round(Math.min(width, height) * 0.006));
  output = erodeMask(dilateMask(output, width, height, r), width, height, r);
  output = erodeMask(output, width, height, 1);
  return { values: output, width, height };
}

/** Máximo numa janela quadrada (raio r), em duas passadas. */
function dilateMask(m: Uint8Array, w: number, h: number, r: number): Uint8Array {
  const t = new Uint8Array(m.length);
  const o = new Uint8Array(m.length);
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      let v = 0;
      for (let k = Math.max(0, x - r); k <= Math.min(w - 1, x + r); k++) if (m[y * w + k]) { v = 255; break; }
      t[y * w + x] = v;
    }
  }
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      let v = 0;
      for (let k = Math.max(0, y - r); k <= Math.min(h - 1, y + r); k++) if (t[k * w + x]) { v = 255; break; }
      o[y * w + x] = v;
    }
  }
  return o;
}

function erodeMask(m: Uint8Array, w: number, h: number, r: number): Uint8Array {
  const inv = new Uint8Array(m.length);
  for (let i = 0; i < m.length; i++) inv[i] = m[i] ? 0 : 255;
  const d = dilateMask(inv, w, h, r);
  const o = new Uint8Array(m.length);
  for (let i = 0; i < m.length; i++) o[i] = d[i] ? 0 : 255;
  return o;
}

/**
 * Ângulo (em graus, até ±35) que deixa a peça "reta": o que a deixa mais simétrica da esquerda para a direita
 * (camiseta, calça, vestido e saia são simétricas; fotografadas tortas, perdem isso). Sem ganho claro, não gira.
 */
export function straightenAngle(m: Mask): number {
  const { values, width: w, height: h } = m;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let y = 0; y < h; y += 3) {
    for (let x = 0; x < w; x += 3) {
      if (values[y * w + x]) {
        xs.push(x - w / 2);
        ys.push(y - h / 2);
      }
    }
  }
  if (xs.length < 50) return 0;
  const G = 96;
  const grid = new Uint8Array(G * G);
  const symmetry = (degrees: number) => {
    const rad = (degrees * Math.PI) / 180;
    const c = Math.cos(rad);
    const s = Math.sin(rad);
    const rx = new Float32Array(xs.length);
    const ry = new Float32Array(xs.length);
    let x0 = Infinity;
    let x1 = -Infinity;
    let y0 = Infinity;
    let y1 = -Infinity;
    for (let i = 0; i < xs.length; i++) {
      rx[i] = xs[i] * c - ys[i] * s;
      ry[i] = xs[i] * s + ys[i] * c;
      if (rx[i] < x0) x0 = rx[i];
      if (rx[i] > x1) x1 = rx[i];
      if (ry[i] < y0) y0 = ry[i];
      if (ry[i] > y1) y1 = ry[i];
    }
    const esc = (G - 1) / Math.max(x1 - x0, y1 - y0, 1);
    grid.fill(0);
    let sum = 0;
    for (let i = 0; i < xs.length; i++) sum += rx[i];
    const cx = sum / xs.length;
    for (let i = 0; i < xs.length; i++) {
      const gx = Math.round((rx[i] - x0) * esc);
      const gy = Math.round((ry[i] - y0) * esc);
      grid[gy * G + gx] = 1;
    }
    const gc = (cx - x0) * esc; // eixo do espelho
    let inter = 0;
    let union = 0;
    for (let gy = 0; gy < G; gy++) {
      for (let gx = 0; gx < G; gx++) {
        const a = grid[gy * G + gx];
        const mx = Math.round(2 * gc - gx);
        const b = mx >= 0 && mx < G ? grid[gy * G + mx] : 0;
        if (a || b) {
          union++;
          if (a && b) inter++;
        }
      }
    }
    return union ? inter / union : 0;
  };
  const base = symmetry(0);
  let best = 0;
  let bestValue = base;
  for (let g = -35; g <= 35; g += 1) {
    if (g === 0) continue;
    const v = symmetry(g);
    if (v > bestValue) {
      bestValue = v;
      best = g;
    }
  }
  if (Math.abs(best) < 2 || bestValue < base + 0.03) return 0;
  return best;
}

function newOne(l: number, a: number) {
  const c = document.createElement("canvas");
  c.width = l;
  c.height = a;
  const ctx = c.getContext("2d");
  if (!ctx) throw new Error("Seu navegador não conseguiu processar a foto");
  return { c, ctx };
}

/** Devolve a foto padronizada em JPEG (até 300 KB), ou null se não deu para separar a peça do fundo. */
export async function standardizePhoto(file: File): Promise<Blob | null> {
  const bitmap = await createImageBitmap(file);
  try {
    // 1) máscara em resolução baixa
    const esc = Math.min(1, MASK_SIDE / Math.max(bitmap.width, bitmap.height));
    const mw = Math.max(8, Math.round(bitmap.width * esc));
    const mh = Math.max(8, Math.round(bitmap.height * esc));
    const low = newOne(mw, mh);
    low.ctx.drawImage(bitmap, 0, 0, mw, mh);
    const mask = segmentPiece(low.ctx.getImageData(0, 0, mw, mh).data, mw, mh);
    if (!mask) return null;

    // 2) recorte em resolução maior: a máscara, suavizada, vira o canal alfa
    const esc2 = Math.min(1, CUTOUT_SIDE / Math.max(bitmap.width, bitmap.height));
    const w = Math.round(bitmap.width * esc2);
    const h = Math.round(bitmap.height * esc2);
    const smallAlpha = newOne(mw, mh);
    const img = smallAlpha.ctx.createImageData(mw, mh);
    for (let i = 0; i < mask.values.length; i++) {
      img.data[i * 4 + 3] = mask.values[i];
      img.data[i * 4] = 0;
    }
    smallAlpha.ctx.putImageData(img, 0, 0);
    const cutout = newOne(w, h);
    cutout.ctx.drawImage(bitmap, 0, 0, w, h);
    cutout.ctx.globalCompositeOperation = "destination-in";
    cutout.ctx.filter = `blur(${Math.max(1, w / 700)}px)`;
    cutout.ctx.drawImage(smallAlpha.c, 0, 0, w, h);
    cutout.ctx.filter = "none";
    cutout.ctx.globalCompositeOperation = "source-over";

    // 3) endireita: gira o recorte pelo ângulo que deixa a peça mais reta
    const degrees = straightenAngle(mask);
    const rad = (degrees * Math.PI) / 180;
    const diag = Math.ceil(Math.hypot(w, h));
    const straight = newOne(diag, diag);
    straight.ctx.translate(diag / 2, diag / 2);
    straight.ctx.rotate(rad);
    straight.ctx.drawImage(cutout.c, -w / 2, -h / 2);

    // 4) caixa da peça (já girada), medida num mapa pequeno do canal alfa
    const lado = 360;
    const k0 = lado / diag;
    const small = newOne(lado, lado);
    small.ctx.drawImage(straight.c, 0, 0, lado, lado);
    const alpha = small.ctx.getImageData(0, 0, lado, lado).data;
    let x0 = lado;
    let y0 = lado;
    let x1 = 0;
    let y1 = 0;
    for (let y = 0; y < lado; y++) {
      for (let x = 0; x < lado; x++) {
        if (alpha[(y * lado + x) * 4 + 3] > 24) {
          if (x < x0) x0 = x;
          if (x > x1) x1 = x;
          if (y < y0) y0 = y;
          if (y > y1) y1 = y;
        }
      }
    }
    const slack = 2; // não corta a ponta da peça por causa da suavização
    const sx = Math.max(0, (x0 - slack) / k0);
    const sy = Math.max(0, (y0 - slack) / k0);
    const sw = Math.min(diag - sx, (x1 - x0 + 1 + 2 * slack) / k0);
    const sh = Math.min(diag - sy, (y1 - y0 + 1 + 2 * slack) / k0);

    // 5) moldura: fundo branco com um leve degradê, peça centralizada com sombra de contato e sombra ampla
    const frame = newOne(FRAME_WIDTH, FRAME_HEIGHT);
    const backdrop = frame.ctx.createRadialGradient(FRAME_WIDTH / 2, FRAME_HEIGHT * 0.45, 80, FRAME_WIDTH / 2, FRAME_HEIGHT * 0.5, FRAME_HEIGHT * 0.78);
    backdrop.addColorStop(0, "#ffffff");
    backdrop.addColorStop(1, "#ece8e3");
    frame.ctx.fillStyle = backdrop;
    frame.ctx.fillRect(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
    const k = Math.min((FRAME_WIDTH * USABLE_AREA.width) / sw, (FRAME_HEIGHT * USABLE_AREA.height) / sh);
    const dw = sw * k;
    const dh = sh * k;
    const dx = (FRAME_WIDTH - dw) / 2;
    const dy = (FRAME_HEIGHT - dh) / 2;
    const layers: [string, number, number][] = [
      ["rgba(45, 30, 30, 0.42)", 22, 14], // sombra ampla, mais escura embaixo
      ["rgba(30, 18, 18, 0.50)", 7, 5], // sombra de contato, junto da borda
    ];
    for (const [color, blurred, offset] of layers) {
      frame.ctx.save();
      frame.ctx.shadowColor = color;
      frame.ctx.shadowBlur = blurred;
      frame.ctx.shadowOffsetY = offset;
      frame.ctx.drawImage(straight.c, sx, sy, sw, sh, dx, dy, dw, dh);
      frame.ctx.restore();
    }

    const jpeg = await new Promise<Blob>((ok, failure) =>
      frame.c.toBlob((b) => (b ? ok(b) : failure(new Error("Falha ao montar a foto"))), "image/jpeg", 0.92),
    );
    return await imageCompression(new File([jpeg], "peca.jpg", { type: "image/jpeg" }), {
      maxSizeMB: PHOTO_LIMIT_KB / 1024,
      maxWidthOrHeight: FRAME_HEIGHT,
      useWebWorker: true,
      fileType: "image/jpeg",
    });
  } finally {
    bitmap.close();
  }
}

/** Foto inteira (sem recortar) reduzida para ir à IA: lado maior até 1024 px, JPEG. */
export async function shrinkPhoto(file: File): Promise<Blob> {
  return imageCompression(file, { maxSizeMB: 0.8, maxWidthOrHeight: 1024, useWebWorker: true, fileType: "image/jpeg" });
}

/** Imagem devolvida pela IA: encaixa na moldura 4:5 sobre branco (sem cortar) e comprime até 300 KB. */
export async function finishAiPhoto(image: Blob): Promise<Blob> {
  const bitmap = await createImageBitmap(image);
  try {
    const { c, ctx } = newOne(FRAME_WIDTH, FRAME_HEIGHT);
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
    const k = Math.min(FRAME_WIDTH / bitmap.width, FRAME_HEIGHT / bitmap.height);
    const w = bitmap.width * k;
    const h = bitmap.height * k;
    ctx.drawImage(bitmap, (FRAME_WIDTH - w) / 2, (FRAME_HEIGHT - h) / 2, w, h);
    const jpeg = await new Promise<Blob>((ok, failure) => c.toBlob((b) => (b ? ok(b) : failure(new Error("Falha ao montar a foto"))), "image/jpeg", 0.92));
    return await imageCompression(new File([jpeg], "peca.jpg", { type: "image/jpeg" }), {
      maxSizeMB: PHOTO_LIMIT_KB / 1024,
      maxWidthOrHeight: FRAME_HEIGHT,
      useWebWorker: true,
      fileType: "image/jpeg",
    });
  } finally {
    bitmap.close();
  }
}
