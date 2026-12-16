/**
 * Finds the piece in the photo with a small segmentation model (U²-Netp, Apache 2.0, 4.5 MB) that runs in the
 * browser: the photo does not leave the device. Unlike a background color test, it recognizes the object, so it
 * copes with a wrinkled sheet, a loose thing next to the piece or a piece whose color is close to the background.
 */
const MODEL_URL = "/models/u2netp.onnx";
const INPUT = 320;
const MEAN = [0.485, 0.456, 0.406];
const STD = [0.229, 0.224, 0.225];

type Runtime = typeof import("onnxruntime-web/wasm");
let loading: Promise<{ ort: Runtime; session: import("onnxruntime-web").InferenceSession }> | null = null;

/** Downloaded only on the first photo; a failure is not kept, so the next photo tries again. */
function load() {
  loading ??= (async () => {
    const ort = await import("onnxruntime-web/wasm");
    ort.env.wasm.wasmPaths = `/ort/${ort.env.versions.web}/`;
    ort.env.wasm.numThreads = 1; // threads would need cross-origin isolation
    const session = await ort.InferenceSession.create(MODEL_URL);
    return { ort, session };
  })().catch((e) => {
    loading = null;
    throw e;
  });
  return loading;
}

/** How much each pixel belongs to the piece (0 to 255), stretched back to width × height. */
export async function modelMask(bitmap: ImageBitmap, width: number, height: number): Promise<Uint8Array> {
  const { ort, session } = await load();
  const canvas = document.createElement("canvas");
  canvas.width = INPUT;
  canvas.height = INPUT;
  const ctx = canvas.getContext("2d", { willReadFrequently: true })!;
  ctx.drawImage(bitmap, 0, 0, INPUT, INPUT);
  const rgba = ctx.getImageData(0, 0, INPUT, INPUT).data;

  let max = 1;
  for (let i = 0; i < rgba.length; i += 4) max = Math.max(max, rgba[i], rgba[i + 1], rgba[i + 2]);
  const area = INPUT * INPUT;
  const input = new Float32Array(3 * area);
  for (let i = 0; i < area; i++) {
    for (let c = 0; c < 3; c++) input[c * area + i] = (rgba[i * 4 + c] / max - MEAN[c]) / STD[c];
  }

  const result = await session.run({ [session.inputNames[0]]: new ort.Tensor("float32", input, [1, 3, INPUT, INPUT]) });
  const out = result[session.outputNames[0]].data as Float32Array;
  let lo = Infinity;
  let hi = -Infinity;
  for (const v of out) {
    if (v < lo) lo = v;
    if (v > hi) hi = v;
  }
  const small = ctx.createImageData(INPUT, INPUT);
  for (let i = 0; i < area; i++) {
    const v = ((out[i] - lo) / (hi - lo || 1)) * 255;
    small.data.set([v, v, v, 255], i * 4);
  }
  ctx.putImageData(small, 0, 0);

  const big = document.createElement("canvas");
  big.width = width;
  big.height = height;
  const bigCtx = big.getContext("2d", { willReadFrequently: true })!;
  bigCtx.imageSmoothingQuality = "high";
  bigCtx.drawImage(canvas, 0, 0, width, height);
  const stretched = bigCtx.getImageData(0, 0, width, height).data;
  const mask = new Uint8Array(width * height);
  // firmer edge: what is doubtful becomes a short ramp instead of a wide halo
  for (let i = 0; i < mask.length; i++) mask[i] = Math.max(0, Math.min(255, (stretched[i * 4] - 90) * (255 / 75)));
  return mask;
}
