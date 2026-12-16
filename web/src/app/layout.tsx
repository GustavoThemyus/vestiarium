import type { Metadata, Viewport } from "next";
import "./globals.css";
import { Providers } from "@/components/providers";
import { THEME_SCRIPT } from "@/lib/appearance";

export const metadata: Metadata = {
  title: "Vestiarium",
  description: "Seu guarda-roupa digital",
  appleWebApp: { capable: true, title: "Vestiarium", statusBarStyle: "default" },
  manifest: "/manifest.webmanifest",
  icons: { apple: "/icons/claro/apple-180.png" },
};

export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  viewportFit: "cover",
  themeColor: "#3f0714",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    // suppressHydrationWarning: the script below adds the "dark" class before React hydrates
    <html lang="pt-BR" className="h-full antialiased" suppressHydrationWarning>
      <head>
        <script dangerouslySetInnerHTML={{ __html: THEME_SCRIPT }} />
      </head>
      <body className="flex min-h-full flex-col">
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
