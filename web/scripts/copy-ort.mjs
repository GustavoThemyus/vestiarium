// Puts the ONNX runtime files in public/ so the app serves them itself. The folder carries the version, so the
// cache of an older one is never mixed with a newer runtime.
import { cpSync, mkdirSync, readFileSync, rmSync } from "node:fs";

const from = "node_modules/onnxruntime-web";
const { version } = JSON.parse(readFileSync(`${from}/package.json`, "utf8"));
rmSync("public/ort", { recursive: true, force: true });
mkdirSync(`public/ort/${version}`, { recursive: true });
for (const file of ["ort-wasm-simd-threaded.wasm", "ort-wasm-simd-threaded.mjs"]) {
  cpSync(`${from}/dist/${file}`, `public/ort/${version}/${file}`);
}
