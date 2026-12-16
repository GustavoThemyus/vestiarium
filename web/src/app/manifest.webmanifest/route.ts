import type { NextRequest } from "next/server";

/**
 * Manifest do app instalável. É uma rota (e não o manifest.ts) porque o ícone muda conforme a escolha dela:
 * a tela Aparência troca o link do manifest para `?i=escuro`. O navegador busca o manifest sem cookies,
 * por isso a escolha viaja na URL, e não em cookie.
 */
const TEMAS = {
  claro: { pasta: "claro", fundo: "#f8f9f3" },
  escuro: { pasta: "escuro", fundo: "#2b060d" },
} as const;

export function GET(request: NextRequest) {
  const tema = request.nextUrl.searchParams.get("i") === "escuro" ? TEMAS.escuro : TEMAS.claro;
  const manifest = {
    id: "/",
    name: "Vestiarium",
    short_name: "Vestiarium",
    description: "Seu guarda-roupa digital",
    lang: "pt-BR",
    start_url: "/pecas",
    scope: "/",
    display: "standalone",
    orientation: "portrait",
    background_color: tema.fundo,
    theme_color: tema.fundo,
    icons: [
      { src: `/icones/${tema.pasta}/icon-192.png`, sizes: "192x192", type: "image/png", purpose: "any" },
      { src: `/icones/${tema.pasta}/icon-512.png`, sizes: "512x512", type: "image/png", purpose: "any" },
      { src: `/icones/${tema.pasta}/icon-maskable-512.png`, sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
  return new Response(JSON.stringify(manifest), {
    headers: { "Content-Type": "application/manifest+json", "Cache-Control": "no-cache" },
  });
}
