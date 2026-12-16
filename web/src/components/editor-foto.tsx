"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { Botao, Sheet } from "./ui";

const LADO_EXPORTADO = 512;

interface Ajuste {
  zoom: number; // 1 = a foto cobre o quadrado
  giro: number; // graus
  x: number; // deslocamento, em fracoes do quadrado
  y: number;
}
const INICIAL: Ajuste = { zoom: 1, giro: 0, x: 0, y: 0 };

/** Desenha a foto com o ajuste no quadrado `lado`. Serve para a previa e para o arquivo final. */
function desenhar(canvas: HTMLCanvasElement, lado: number, img: ImageBitmap, a: Ajuste) {
  canvas.width = lado;
  canvas.height = lado;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;
  ctx.fillStyle = "#1a1a1a";
  ctx.fillRect(0, 0, lado, lado);
  const base = lado / Math.min(img.width, img.height); // zoom 1 cobre o quadrado
  ctx.save();
  ctx.translate(lado / 2 + a.x * lado, lado / 2 + a.y * lado);
  ctx.rotate((a.giro * Math.PI) / 180);
  ctx.scale(base * a.zoom, base * a.zoom);
  ctx.drawImage(img, -img.width / 2, -img.height / 2);
  ctx.restore();
}

/**
 * Editor da foto de perfil: arrastar move, dois dedos dão zoom e giram, e há controles para quem prefere
 * deslizar. O recorte é redondo, igual ao que aparece no app.
 */
export function EditorDeFoto({
  arquivo,
  aoCancelar,
  aoSalvar,
}: {
  arquivo: File | null;
  aoCancelar: () => void;
  aoSalvar: (foto: Blob) => Promise<void>;
}) {
  return (
    <Sheet aberto={arquivo !== null} onFechar={aoCancelar} titulo="Ajustar foto">
      {arquivo && <Editor key={`${arquivo.name}-${arquivo.lastModified}`} arquivo={arquivo} aoCancelar={aoCancelar} aoSalvar={aoSalvar} />}
    </Sheet>
  );
}

function Editor({ arquivo, aoCancelar, aoSalvar }: { arquivo: File; aoCancelar: () => void; aoSalvar: (foto: Blob) => Promise<void> }) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const quadroRef = useRef<HTMLDivElement>(null);
  const [img, setImg] = useState<ImageBitmap | null>(null);
  const [ajuste, setAjuste] = useState<Ajuste>(INICIAL);
  const [erro, setErro] = useState<string | null>(null);
  const [salvando, setSalvando] = useState(false);
  const dedos = useRef(new Map<number, { x: number; y: number }>());
  const gesto = useRef<{ dist: number; ang: number; zoom: number; giro: number } | null>(null);

  useEffect(() => {
    let vivo = true;
    createImageBitmap(arquivo).then(
      (b) => (vivo ? setImg(b) : b.close()),
      () => vivo && setErro("Não consegui abrir essa imagem. Tente outra foto."),
    );
    return () => {
      vivo = false;
    };
  }, [arquivo]);

  const lado = useCallback(() => quadroRef.current?.clientWidth ?? 280, []);

  useEffect(() => {
    if (img && canvasRef.current) desenhar(canvasRef.current, Math.round(lado() * Math.min(2, window.devicePixelRatio || 1)), img, ajuste);
  }, [img, ajuste, lado]);

  const mudar = (p: Partial<Ajuste>) => setAjuste((a) => ({ ...a, ...p }));

  function aoApertar(e: React.PointerEvent) {
    e.currentTarget.setPointerCapture(e.pointerId);
    dedos.current.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (dedos.current.size === 2) {
      const [a, b] = [...dedos.current.values()];
      gesto.current = {
        dist: Math.hypot(b.x - a.x, b.y - a.y) || 1,
        ang: Math.atan2(b.y - a.y, b.x - a.x),
        zoom: ajuste.zoom,
        giro: ajuste.giro,
      };
    }
  }

  function aoMover(e: React.PointerEvent) {
    const antes = dedos.current.get(e.pointerId);
    if (!antes) return;
    const agora = { x: e.clientX, y: e.clientY };
    dedos.current.set(e.pointerId, agora);
    if (dedos.current.size >= 2 && gesto.current) {
      const [a, b] = [...dedos.current.values()];
      const dist = Math.hypot(b.x - a.x, b.y - a.y) || 1;
      const ang = Math.atan2(b.y - a.y, b.x - a.x);
      const g = gesto.current;
      mudar({
        zoom: Math.min(4, Math.max(1, g.zoom * (dist / g.dist))),
        giro: ((g.giro + ((ang - g.ang) * 180) / Math.PI + 540) % 360) - 180,
      });
    } else if (dedos.current.size === 1) {
      const l = lado();
      setAjuste((a) => ({
        ...a,
        x: Math.min(1, Math.max(-1, a.x + (agora.x - antes.x) / l)),
        y: Math.min(1, Math.max(-1, a.y + (agora.y - antes.y) / l)),
      }));
    }
  }

  function aoSoltar(e: React.PointerEvent) {
    dedos.current.delete(e.pointerId);
    gesto.current = null;
  }

  async function salvar() {
    if (!img) return;
    setErro(null);
    setSalvando(true);
    try {
      const saida = document.createElement("canvas");
      desenhar(saida, LADO_EXPORTADO, img, ajuste);
      const blob = await new Promise<Blob>((ok, falha) =>
        saida.toBlob((b) => (b ? ok(b) : falha(new Error("Falha ao gerar a foto"))), "image/jpeg", 0.9),
      );
      await aoSalvar(blob);
    } catch (e) {
      setErro(e instanceof Error ? e.message : "Não consegui salvar a foto");
      setSalvando(false);
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <div
        ref={quadroRef}
        onPointerDown={aoApertar}
        onPointerMove={aoMover}
        onPointerUp={aoSoltar}
        onPointerCancel={aoSoltar}
        className="relative mx-auto aspect-square w-full max-w-72 touch-none select-none overflow-hidden rounded-3xl bg-cartao"
      >
        <canvas ref={canvasRef} className="absolute inset-0 h-full w-full" />
        {/* a parte de fora do circulo escurece: o que fica dentro e o que vira foto de perfil */}
        <div aria-hidden className="pointer-events-none absolute inset-0 rounded-full shadow-[0_0_0_999px_rgba(0,0,0,0.55)] ring-2 ring-white/80" />
        {!img && !erro && <p className="absolute inset-0 flex items-center justify-center text-sm text-tinta/60">Abrindo…</p>}
      </div>
      <p className="text-center text-xs text-tinta/55">Arraste para posicionar. Com dois dedos, aproxime para dar zoom e gire.</p>

      <label className="block">
        <span className="mb-1 flex justify-between text-sm text-tinta/70">
          <span>Zoom</span>
          <span>{ajuste.zoom.toFixed(1)}×</span>
        </span>
        <input type="range" min={1} max={4} step={0.01} value={ajuste.zoom} onChange={(e) => mudar({ zoom: Number(e.target.value) })} className="h-8 w-full accent-vinho" />
      </label>
      <label className="block">
        <span className="mb-1 flex justify-between text-sm text-tinta/70">
          <span>Rotação</span>
          <span>{Math.round(ajuste.giro)}°</span>
        </span>
        <input type="range" min={-180} max={180} step={1} value={ajuste.giro} onChange={(e) => mudar({ giro: Number(e.target.value) })} className="h-8 w-full accent-vinho" />
      </label>
      <div className="flex gap-3">
        <Botao variante="secundario" tamanho="pequeno" className="flex-1" onClick={() => mudar({ giro: ((ajuste.giro + 90 + 540) % 360) - 180 })}>
          Girar 90°
        </Botao>
        <Botao variante="secundario" tamanho="pequeno" className="flex-1" onClick={() => setAjuste(INICIAL)}>
          Restaurar
        </Botao>
      </div>

      {erro && <p role="alert" className="rounded-2xl bg-red-50 px-4 py-3 text-sm text-red-800 dark:bg-red-950/50 dark:text-red-200">{erro}</p>}
      <div className="flex gap-3">
        <Botao variante="secundario" className="flex-1" onClick={aoCancelar} disabled={salvando}>
          Cancelar
        </Botao>
        <Botao className="flex-1" onClick={salvar} disabled={!img || salvando}>
          {salvando ? "Salvando…" : "Usar foto"}
        </Botao>
      </div>
    </div>
  );
}
