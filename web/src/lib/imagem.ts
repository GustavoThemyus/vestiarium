import imageCompression from "browser-image-compression";

export const LIMITE_FOTO_KB = 300; // RNF-04

/**
 * Recorte quadrado central (risco 3: foto de roupa na cama fica feia na colagem) e compressao no
 * navegador, antes de qualquer upload. Devolve um JPEG de no maximo 300 KB.
 */
export async function prepararFoto(arquivo: File): Promise<Blob> {
  const bitmap = await createImageBitmap(arquivo);
  const lado = Math.min(bitmap.width, bitmap.height);
  const alvo = Math.min(lado, 1024);
  const canvas = document.createElement("canvas");
  canvas.width = alvo;
  canvas.height = alvo;
  const ctx = canvas.getContext("2d");
  if (!ctx) throw new Error("Seu navegador não conseguiu processar a foto");
  ctx.drawImage(bitmap, (bitmap.width - lado) / 2, (bitmap.height - lado) / 2, lado, lado, 0, 0, alvo, alvo);
  bitmap.close();

  const quadrado = await new Promise<Blob>((ok, falha) =>
    canvas.toBlob((b) => (b ? ok(b) : falha(new Error("Falha ao recortar a foto"))), "image/jpeg", 0.9),
  );
  const comprimida = await imageCompression(new File([quadrado], "peca.jpg", { type: "image/jpeg" }), {
    maxSizeMB: LIMITE_FOTO_KB / 1024,
    maxWidthOrHeight: 1024,
    useWebWorker: true,
    fileType: "image/jpeg",
  });
  return comprimida;
}

/* ---------------------------------------------------------------------------------------------------------------
 * Foto padronizada: a peça recortada do fundo, centralizada numa moldura fixa de 4:5, sobre branco com sombra suave.
 * Tudo no navegador (a foto não sai do aparelho) e sem modelo de IA: parte do princípio de que o fundo é liso
 * (cama, chão, parede). Se não conseguir separar a peça, devolve null e o app fica com a foto original.
 * ------------------------------------------------------------------------------------------------------------- */

export const MOLDURA_LARGURA = 800;
export const MOLDURA_ALTURA = 1000; // 4:5
const AREA_UTIL = { largura: 0.8, altura: 0.74 }; // a peça ocupa no máximo isso da moldura
const LADO_DA_MASCARA = 640;
const LADO_DO_RECORTE = 1400;

type Mascara = { dados: Uint8Array; largura: number; altura: number };

function luma(r: number, g: number, b: number) {
  return 0.299 * r + 0.587 * g + 0.114 * b;
}

/** Distância entre duas cores dando menos peso ao brilho: sombra e dobra não são "outra cor". */
function distancia(r1: number, g1: number, b1: number, r2: number, g2: number, b2: number) {
  const y1 = luma(r1, g1, b1);
  const y2 = luma(r2, g2, b2);
  const dy = y1 - y2;
  const dcb = (b1 - y1) * 0.564 - (b2 - y2) * 0.564;
  const dcr = (r1 - y1) * 0.713 - (r2 - y2) * 0.713;
  return Math.sqrt(0.35 * dy * dy + dcb * dcb + dcr * dcr);
}

function mediana(v: number[]) {
  const o = [...v].sort((a, b) => a - b);
  return o[Math.floor(o.length / 2)] ?? 0;
}

/**
 * Cresce o fundo a partir das bordas da foto e chama de peça tudo o que o fundo não alcançou.
 * Dois limites: o passo entre pixels vizinhos (acompanha degradê e luz) e a distância até a cor mediana da borda
 * (impede que o fundo "escorra" por dentro da peça).
 */
export function separarPeca(rgba: Uint8ClampedArray, largura: number, altura: number): Mascara | null {
  const n = largura * altura;
  const px = (i: number, c: number) => rgba[i * 4 + c];
  // cor do fundo: mediana de uma moldura de 3% nas bordas
  const margem = Math.max(2, Math.round(Math.min(largura, altura) * 0.03));
  const rs: number[] = [];
  const gs: number[] = [];
  const bs: number[] = [];
  for (let y = 0; y < altura; y += 2) {
    for (let x = 0; x < largura; x += 2) {
      if (x < margem || y < margem || x >= largura - margem || y >= altura - margem) {
        const i = y * largura + x;
        rs.push(px(i, 0));
        gs.push(px(i, 1));
        bs.push(px(i, 2));
      }
    }
  }
  const [br, bg, bb] = [mediana(rs), mediana(gs), mediana(bs)];
  const PASSO = 7;
  const GLOBAL = 30;

  const fundo = new Uint8Array(n);
  const fila = new Int32Array(n);
  let ini = 0;
  let fim = 0;
  const semear = (i: number) => {
    if (fundo[i]) return;
    if (distancia(px(i, 0), px(i, 1), px(i, 2), br, bg, bb) > GLOBAL) return;
    fundo[i] = 1;
    fila[fim++] = i;
  };
  for (let x = 0; x < largura; x++) {
    semear(x);
    semear((altura - 1) * largura + x);
  }
  for (let y = 0; y < altura; y++) {
    semear(y * largura);
    semear(y * largura + largura - 1);
  }
  while (ini < fim) {
    const i = fila[ini++];
    const x = i % largura;
    const y = (i - x) / largura;
    const r = px(i, 0);
    const g = px(i, 1);
    const b = px(i, 2);
    const vizinhos = [x > 0 ? i - 1 : -1, x < largura - 1 ? i + 1 : -1, y > 0 ? i - largura : -1, y < altura - 1 ? i + largura : -1];
    for (const j of vizinhos) {
      if (j < 0 || fundo[j]) continue;
      const r2 = px(j, 0);
      const g2 = px(j, 1);
      const b2 = px(j, 2);
      if (distancia(r, g, b, r2, g2, b2) <= PASSO && distancia(r2, g2, b2, br, bg, bb) <= GLOBAL) {
        fundo[j] = 1;
        fila[fim++] = j;
      }
    }
  }

  // peça = o que sobrou; fica só o maior pedaço contínuo (tira sujeira e objetos soltos)
  const peca = new Uint8Array(n);
  for (let i = 0; i < n; i++) peca[i] = fundo[i] ? 0 : 1;
  const rotulo = new Int32Array(n);
  let melhorTam = 0;
  let atual = 0;
  for (let s = 0; s < n; s++) {
    if (!peca[s] || rotulo[s]) continue;
    atual++;
    let tam = 0;
    let a = 0;
    let z = 0;
    fila[z++] = s;
    rotulo[s] = atual;
    while (a < z) {
      const i = fila[a++];
      tam++;
      const x = i % largura;
      const viz = [x > 0 ? i - 1 : -1, x < largura - 1 ? i + 1 : -1, i >= largura ? i - largura : -1, i < n - largura ? i + largura : -1];
      for (const j of viz) {
        if (j >= 0 && peca[j] && !rotulo[j]) {
          rotulo[j] = atual;
          fila[z++] = j;
        }
      }
    }
    if (tam > melhorTam) melhorTam = tam;
  }
  const proporcao = melhorTam / n;
  // sem peça visível, ou o "fundo" não chegou a lugar nenhum (peça da cor do fundo, fundo cheio de coisa): desiste
  if (proporcao < 0.04 || proporcao > 0.88) return null;
  // guarda todo pedaço relevante (par de sapatos, brincos, peça em duas partes) e não só o maior
  const tamanhos = new Int32Array(atual + 1);
  for (let i = 0; i < n; i++) tamanhos[rotulo[i]]++;
  let saida: Uint8Array = new Uint8Array(n);
  for (let i = 0; i < n; i++) saida[i] = rotulo[i] && tamanhos[rotulo[i]] >= melhorTam * 0.12 ? 255 : 0;
  // fecha frestas pequenas (peça com fio ou costura da cor do fundo) e tira o contorno de 1px que ainda é fundo
  const r = Math.max(2, Math.round(Math.min(largura, altura) * 0.006));
  saida = erodirMascara(dilatarMascara(saida, largura, altura, r), largura, altura, r);
  saida = erodirMascara(saida, largura, altura, 1);
  return { dados: saida, largura, altura };
}

/** Máximo numa janela quadrada (raio r), em duas passadas. */
function dilatarMascara(m: Uint8Array, w: number, h: number, r: number): Uint8Array {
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

function erodirMascara(m: Uint8Array, w: number, h: number, r: number): Uint8Array {
  const inv = new Uint8Array(m.length);
  for (let i = 0; i < m.length; i++) inv[i] = m[i] ? 0 : 255;
  const d = dilatarMascara(inv, w, h, r);
  const o = new Uint8Array(m.length);
  for (let i = 0; i < m.length; i++) o[i] = d[i] ? 0 : 255;
  return o;
}

/**
 * Ângulo (em graus, até ±35) que deixa a peça "reta": o que a deixa mais simétrica da esquerda para a direita
 * (camiseta, calça, vestido e saia são simétricas; fotografadas tortas, perdem isso). Sem ganho claro, não gira.
 */
export function anguloParaEndireitar(m: Mascara): number {
  const { dados, largura: w, altura: h } = m;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let y = 0; y < h; y += 3) {
    for (let x = 0; x < w; x += 3) {
      if (dados[y * w + x]) {
        xs.push(x - w / 2);
        ys.push(y - h / 2);
      }
    }
  }
  if (xs.length < 50) return 0;
  const G = 96;
  const grade = new Uint8Array(G * G);
  const simetria = (graus: number) => {
    const rad = (graus * Math.PI) / 180;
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
    grade.fill(0);
    let soma = 0;
    for (let i = 0; i < xs.length; i++) soma += rx[i];
    const cx = soma / xs.length;
    for (let i = 0; i < xs.length; i++) {
      const gx = Math.round((rx[i] - x0) * esc);
      const gy = Math.round((ry[i] - y0) * esc);
      grade[gy * G + gx] = 1;
    }
    const gc = (cx - x0) * esc; // eixo do espelho
    let inter = 0;
    let uniao = 0;
    for (let gy = 0; gy < G; gy++) {
      for (let gx = 0; gx < G; gx++) {
        const a = grade[gy * G + gx];
        const mx = Math.round(2 * gc - gx);
        const b = mx >= 0 && mx < G ? grade[gy * G + mx] : 0;
        if (a || b) {
          uniao++;
          if (a && b) inter++;
        }
      }
    }
    return uniao ? inter / uniao : 0;
  };
  const base = simetria(0);
  let melhor = 0;
  let melhorValor = base;
  for (let g = -35; g <= 35; g += 1) {
    if (g === 0) continue;
    const v = simetria(g);
    if (v > melhorValor) {
      melhorValor = v;
      melhor = g;
    }
  }
  if (Math.abs(melhor) < 2 || melhorValor < base + 0.03) return 0;
  return melhor;
}

function nova(l: number, a: number) {
  const c = document.createElement("canvas");
  c.width = l;
  c.height = a;
  const ctx = c.getContext("2d");
  if (!ctx) throw new Error("Seu navegador não conseguiu processar a foto");
  return { c, ctx };
}

/** Devolve a foto padronizada em JPEG (até 300 KB), ou null se não deu para separar a peça do fundo. */
export async function padronizarFoto(arquivo: File): Promise<Blob | null> {
  const bitmap = await createImageBitmap(arquivo);
  try {
    // 1) máscara em resolução baixa
    const esc = Math.min(1, LADO_DA_MASCARA / Math.max(bitmap.width, bitmap.height));
    const mw = Math.max(8, Math.round(bitmap.width * esc));
    const mh = Math.max(8, Math.round(bitmap.height * esc));
    const baixa = nova(mw, mh);
    baixa.ctx.drawImage(bitmap, 0, 0, mw, mh);
    const mascara = separarPeca(baixa.ctx.getImageData(0, 0, mw, mh).data, mw, mh);
    if (!mascara) return null;

    // 2) recorte em resolução maior: a máscara, suavizada, vira o canal alfa
    const esc2 = Math.min(1, LADO_DO_RECORTE / Math.max(bitmap.width, bitmap.height));
    const w = Math.round(bitmap.width * esc2);
    const h = Math.round(bitmap.height * esc2);
    const alfaPequeno = nova(mw, mh);
    const img = alfaPequeno.ctx.createImageData(mw, mh);
    for (let i = 0; i < mascara.dados.length; i++) {
      img.data[i * 4 + 3] = mascara.dados[i];
      img.data[i * 4] = 0;
    }
    alfaPequeno.ctx.putImageData(img, 0, 0);
    const recorte = nova(w, h);
    recorte.ctx.drawImage(bitmap, 0, 0, w, h);
    recorte.ctx.globalCompositeOperation = "destination-in";
    recorte.ctx.filter = `blur(${Math.max(1, w / 700)}px)`;
    recorte.ctx.drawImage(alfaPequeno.c, 0, 0, w, h);
    recorte.ctx.filter = "none";
    recorte.ctx.globalCompositeOperation = "source-over";

    // 3) endireita: gira o recorte pelo ângulo que deixa a peça mais reta
    const graus = anguloParaEndireitar(mascara);
    const rad = (graus * Math.PI) / 180;
    const diag = Math.ceil(Math.hypot(w, h));
    const reto = nova(diag, diag);
    reto.ctx.translate(diag / 2, diag / 2);
    reto.ctx.rotate(rad);
    reto.ctx.drawImage(recorte.c, -w / 2, -h / 2);

    // 4) caixa da peça (já girada), medida num mapa pequeno do canal alfa
    const lado = 360;
    const k0 = lado / diag;
    const pequeno = nova(lado, lado);
    pequeno.ctx.drawImage(reto.c, 0, 0, lado, lado);
    const alfa = pequeno.ctx.getImageData(0, 0, lado, lado).data;
    let x0 = lado;
    let y0 = lado;
    let x1 = 0;
    let y1 = 0;
    for (let y = 0; y < lado; y++) {
      for (let x = 0; x < lado; x++) {
        if (alfa[(y * lado + x) * 4 + 3] > 24) {
          if (x < x0) x0 = x;
          if (x > x1) x1 = x;
          if (y < y0) y0 = y;
          if (y > y1) y1 = y;
        }
      }
    }
    const folga = 2; // não corta a ponta da peça por causa da suavização
    const sx = Math.max(0, (x0 - folga) / k0);
    const sy = Math.max(0, (y0 - folga) / k0);
    const sw = Math.min(diag - sx, (x1 - x0 + 1 + 2 * folga) / k0);
    const sh = Math.min(diag - sy, (y1 - y0 + 1 + 2 * folga) / k0);

    // 5) moldura: fundo branco com um leve degradê, peça centralizada com sombra de contato e sombra ampla
    const moldura = nova(MOLDURA_LARGURA, MOLDURA_ALTURA);
    const fundo = moldura.ctx.createRadialGradient(MOLDURA_LARGURA / 2, MOLDURA_ALTURA * 0.45, 80, MOLDURA_LARGURA / 2, MOLDURA_ALTURA * 0.5, MOLDURA_ALTURA * 0.78);
    fundo.addColorStop(0, "#ffffff");
    fundo.addColorStop(1, "#ece8e3");
    moldura.ctx.fillStyle = fundo;
    moldura.ctx.fillRect(0, 0, MOLDURA_LARGURA, MOLDURA_ALTURA);
    const k = Math.min((MOLDURA_LARGURA * AREA_UTIL.largura) / sw, (MOLDURA_ALTURA * AREA_UTIL.altura) / sh);
    const dw = sw * k;
    const dh = sh * k;
    const dx = (MOLDURA_LARGURA - dw) / 2;
    const dy = (MOLDURA_ALTURA - dh) / 2;
    const camadas: [string, number, number][] = [
      ["rgba(45, 30, 30, 0.42)", 22, 14], // sombra ampla, mais escura embaixo
      ["rgba(30, 18, 18, 0.50)", 7, 5], // sombra de contato, junto da borda
    ];
    for (const [cor, borrao, deslocamento] of camadas) {
      moldura.ctx.save();
      moldura.ctx.shadowColor = cor;
      moldura.ctx.shadowBlur = borrao;
      moldura.ctx.shadowOffsetY = deslocamento;
      moldura.ctx.drawImage(reto.c, sx, sy, sw, sh, dx, dy, dw, dh);
      moldura.ctx.restore();
    }

    const jpeg = await new Promise<Blob>((ok, falha) =>
      moldura.c.toBlob((b) => (b ? ok(b) : falha(new Error("Falha ao montar a foto"))), "image/jpeg", 0.92),
    );
    return await imageCompression(new File([jpeg], "peca.jpg", { type: "image/jpeg" }), {
      maxSizeMB: LIMITE_FOTO_KB / 1024,
      maxWidthOrHeight: MOLDURA_ALTURA,
      useWebWorker: true,
      fileType: "image/jpeg",
    });
  } finally {
    bitmap.close();
  }
}

/** Foto inteira (sem recortar) reduzida para ir à IA: lado maior até 1024 px, JPEG. */
export async function reduzirFoto(arquivo: File): Promise<Blob> {
  return imageCompression(arquivo, { maxSizeMB: 0.8, maxWidthOrHeight: 1024, useWebWorker: true, fileType: "image/jpeg" });
}

/** Imagem devolvida pela IA: encaixa na moldura 4:5 sobre branco (sem cortar) e comprime até 300 KB. */
export async function finalizarFotoIa(imagem: Blob): Promise<Blob> {
  const bitmap = await createImageBitmap(imagem);
  try {
    const { c, ctx } = nova(MOLDURA_LARGURA, MOLDURA_ALTURA);
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(0, 0, MOLDURA_LARGURA, MOLDURA_ALTURA);
    const k = Math.min(MOLDURA_LARGURA / bitmap.width, MOLDURA_ALTURA / bitmap.height);
    const w = bitmap.width * k;
    const h = bitmap.height * k;
    ctx.drawImage(bitmap, (MOLDURA_LARGURA - w) / 2, (MOLDURA_ALTURA - h) / 2, w, h);
    const jpeg = await new Promise<Blob>((ok, falha) => c.toBlob((b) => (b ? ok(b) : falha(new Error("Falha ao montar a foto"))), "image/jpeg", 0.92));
    return await imageCompression(new File([jpeg], "peca.jpg", { type: "image/jpeg" }), {
      maxSizeMB: LIMITE_FOTO_KB / 1024,
      maxWidthOrHeight: MOLDURA_ALTURA,
      useWebWorker: true,
      fileType: "image/jpeg",
    });
  } finally {
    bitmap.close();
  }
}
