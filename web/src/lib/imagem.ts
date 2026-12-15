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
