import type { NextRequest } from "next/server";

/**
 * Manifest of the installable app. It is a route (and not manifest.ts) because the icon changes with the user's
 * choice: the Appearance screen switches the manifest link to `?i=escuro`. The browser fetches the manifest
 * without cookies, so the choice travels in the URL and not in a cookie.
 */
const THEMES = {
  light: { folder: "claro", backdrop: "#f8f9f3" },
  dark: { folder: "escuro", backdrop: "#16030a" },
} as const;

export function GET(request: NextRequest) {
  const theme = request.nextUrl.searchParams.get("i") === "escuro" ? THEMES.dark : THEMES.light;
  const manifest = {
    id: "/",
    name: "Vestiarium",
    short_name: "Vestiarium",
    description: "Seu guarda-roupa digital",
    lang: "pt-BR",
    start_url: "/pieces",
    scope: "/",
    display: "standalone",
    orientation: "portrait",
    background_color: theme.backdrop,
    theme_color: theme.backdrop,
    icons: [
      { src: `/icons/${theme.folder}/icon-192.png`, sizes: "192x192", type: "image/png", purpose: "any" },
      { src: `/icons/${theme.folder}/icon-512.png`, sizes: "512x512", type: "image/png", purpose: "any" },
      { src: `/icons/${theme.folder}/icon-maskable-512.png`, sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
  return new Response(JSON.stringify(manifest), {
    headers: { "Content-Type": "application/manifest+json", "Cache-Control": "no-cache" },
  });
}
