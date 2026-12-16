"use client";

import { Check, RotateCw, Undo2, X } from "lucide-react";
import { useCallback, useEffect, useRef, useState } from "react";
import { Button, Sheet } from "./ui";
import { tr, useT } from "@/lib/i18n";

const EXPORT_SIDE = 512;

interface Adjustment {
  zoom: number; // 1 = the photo covers the square
  rotation: number; // degrees
  x: number; // offset, in fractions of the square
  y: number;
}
const INITIAL: Adjustment = { zoom: 1, rotation: 0, x: 0, y: 0 };

/**
 * Draws the photo with the adjustment in the square of side `lado`. Used for the preview and for the final file.
 */
function draw(canvas: HTMLCanvasElement, lado: number, img: ImageBitmap, a: Adjustment) {
  canvas.width = lado;
  canvas.height = lado;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;
  ctx.fillStyle = "#1a1a1a";
  ctx.fillRect(0, 0, lado, lado);
  const base = lado / Math.min(img.width, img.height); // zoom 1 covers the square
  ctx.save();
  ctx.translate(lado / 2 + a.x * lado, lado / 2 + a.y * lado);
  ctx.rotate((a.rotation * Math.PI) / 180);
  ctx.scale(base * a.zoom, base * a.zoom);
  ctx.drawImage(img, -img.width / 2, -img.height / 2);
  ctx.restore();
}

/**
 * Profile photo editor: drag to move, two fingers to zoom and rotate, plus controls for those who prefer
 * sliding. The crop is round, as it appears in the app.
 */
export function PhotoEditor({
  file,
  onCancel,
  onSave,
}: {
  file: File | null;
  onCancel: () => void;
  onSave: (photo: Blob) => Promise<void>;
}) {
  const t = useT();
  return (
    <Sheet open={file !== null} onClose={onCancel} title={t("Ajustar foto")}>
      {file && <Editor key={`${file.name}-${file.lastModified}`} file={file} onCancel={onCancel} onSave={onSave} />}
    </Sheet>
  );
}

function Editor({ file, onCancel, onSave }: { file: File; onCancel: () => void; onSave: (photo: Blob) => Promise<void> }) {
  const t = useT();
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const frameRef = useRef<HTMLDivElement>(null);
  const [img, setImg] = useState<ImageBitmap | null>(null);
  const [adjustment, setAdjustment] = useState<Adjustment>(INITIAL);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const fingers = useRef(new Map<number, { x: number; y: number }>());
  const gesture = useRef<{ dist: number; ang: number; zoom: number; rotation: number } | null>(null);

  useEffect(() => {
    let alive = true;
    createImageBitmap(file).then(
      (b) => (alive ? setImg(b) : b.close()),
      () => alive && setError(tr("Não consegui abrir essa imagem. Tente outra foto.")),
    );
    return () => {
      alive = false;
    };
  }, [file]);

  const lado = useCallback(() => frameRef.current?.clientWidth ?? 280, []);

  useEffect(() => {
    if (img && canvasRef.current) draw(canvasRef.current, Math.round(lado() * Math.min(2, window.devicePixelRatio || 1)), img, adjustment);
  }, [img, adjustment, lado]);

  const change = (p: Partial<Adjustment>) => setAdjustment((a) => ({ ...a, ...p }));

  function onPress(e: React.PointerEvent) {
    e.currentTarget.setPointerCapture(e.pointerId);
    fingers.current.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (fingers.current.size === 2) {
      const [a, b] = [...fingers.current.values()];
      gesture.current = {
        dist: Math.hypot(b.x - a.x, b.y - a.y) || 1,
        ang: Math.atan2(b.y - a.y, b.x - a.x),
        zoom: adjustment.zoom,
        rotation: adjustment.rotation,
      };
    }
  }

  function onMove(e: React.PointerEvent) {
    const before = fingers.current.get(e.pointerId);
    if (!before) return;
    const now = { x: e.clientX, y: e.clientY };
    fingers.current.set(e.pointerId, now);
    if (fingers.current.size >= 2 && gesture.current) {
      const [a, b] = [...fingers.current.values()];
      const dist = Math.hypot(b.x - a.x, b.y - a.y) || 1;
      const ang = Math.atan2(b.y - a.y, b.x - a.x);
      const g = gesture.current;
      change({
        zoom: Math.min(4, Math.max(1, g.zoom * (dist / g.dist))),
        rotation: ((g.rotation + ((ang - g.ang) * 180) / Math.PI + 540) % 360) - 180,
      });
    } else if (fingers.current.size === 1) {
      const l = lado();
      setAdjustment((a) => ({
        ...a,
        x: Math.min(1, Math.max(-1, a.x + (now.x - before.x) / l)),
        y: Math.min(1, Math.max(-1, a.y + (now.y - before.y) / l)),
      }));
    }
  }

  function onRelease(e: React.PointerEvent) {
    fingers.current.delete(e.pointerId);
    gesture.current = null;
  }

  async function save() {
    if (!img) return;
    setError(null);
    setSaving(true);
    try {
      const output = document.createElement("canvas");
      draw(output, EXPORT_SIDE, img, adjustment);
      const blob = await new Promise<Blob>((ok, failure) =>
        output.toBlob((b) => (b ? ok(b) : failure(new Error(t("Falha ao gerar a foto")))), "image/jpeg", 0.9),
      );
      await onSave(blob);
    } catch (e) {
      setError(e instanceof Error ? e.message : t("Não consegui salvar a foto"));
      setSaving(false);
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <div
        ref={frameRef}
        onPointerDown={onPress}
        onPointerMove={onMove}
        onPointerUp={onRelease}
        onPointerCancel={onRelease}
        className="relative mx-auto aspect-square w-full max-w-72 touch-none select-none overflow-hidden rounded-3xl bg-card"
      >
        <canvas ref={canvasRef} className="absolute inset-0 h-full w-full" />
        {/* the part outside the circle is darkened: what is inside is what becomes the profile photo */}
        <div aria-hidden className="pointer-events-none absolute inset-0 rounded-full shadow-[0_0_0_999px_rgba(0,0,0,0.55)] ring-2 ring-white/80" />
        {!img && !error && <p className="absolute inset-0 flex items-center justify-center text-sm text-ink/60">{t("Abrindo…")}</p>}
      </div>
      <p className="text-center text-xs text-ink/55">{t("Arraste para posicionar. Com dois dedos, aproxime para dar zoom e gire.")}</p>

      <label className="block">
        <span className="mb-1 flex justify-between text-sm text-ink/70">
          <span>{t("Zoom")}</span>
          <span>{adjustment.zoom.toFixed(1)}×</span>
        </span>
        <input type="range" min={1} max={4} step={0.01} value={adjustment.zoom} onChange={(e) => change({ zoom: Number(e.target.value) })} className="h-8 w-full accent-wine" />
      </label>
      <label className="block">
        <span className="mb-1 flex justify-between text-sm text-ink/70">
          <span>{t("Rotação")}</span>
          <span>{Math.round(adjustment.rotation)}°</span>
        </span>
        <input type="range" min={-180} max={180} step={1} value={adjustment.rotation} onChange={(e) => change({ rotation: Number(e.target.value) })} className="h-8 w-full accent-wine" />
      </label>
      <div className="flex gap-3">
        <Button variant="secondary" size="small" className="flex-1" onClick={() => change({ rotation: ((adjustment.rotation + 90 + 540) % 360) - 180 })}>
          <RotateCw />
          {t("Girar 90°")}
        </Button>
        <Button variant="secondary" size="small" className="flex-1" onClick={() => setAdjustment(INITIAL)}>
          <Undo2 />
          {t("Restaurar")}
        </Button>
      </div>

      {error && <p role="alert" className="rounded-2xl bg-red-50 px-4 py-3 text-sm text-red-800 dark:bg-red-950/50 dark:text-red-200">{error}</p>}
      <div className="flex gap-3">
        <Button variant="secondary" className="flex-1" onClick={onCancel} disabled={saving}>
          <X />
          {t("Cancelar")}
        </Button>
        <Button className="flex-1" onClick={save} disabled={!img || saving}>
          <Check />
          {saving ? t("Salvando…") : t("Usar foto")}
        </Button>
      </div>
    </div>
  );
}
