import type { NextConfig } from "next";

/** Old Portuguese addresses (bookmarks, installed shortcuts) and the English ones they became. */
const RENAMED: [string, string][] = [
  ["/pecas/nova", "/pieces/new"],
  ["/pecas/:path*", "/pieces/:path*"],
  ["/montar", "/build"],
  ["/agenda", "/schedule"],
  ["/sugerir", "/suggest"],
  ["/estatisticas", "/stats"],
  ["/ocasioes", "/occasions"],
  ["/preferencias", "/preferences"],
  ["/aparencia", "/appearance"],
  ["/catalogos/categorias", "/catalogs/categories"],
  ["/catalogos/cores", "/catalogs/colors"],
  ["/catalogos/estampas", "/catalogs/patterns"],
  ["/catalogos/tecidos", "/catalogs/fabrics"],
  ["/catalogos/comprimentos-manga", "/catalogs/sleeve-lengths"],
  ["/mais", "/more"],
  ["/conta", "/account"],
  ["/contas", "/accounts"],
  ["/icones/:path*", "/icons/:path*"],
];

const nextConfig: NextConfig = {
  reactCompiler: true,
  redirects: async () => RENAMED.map(([source, destination]) => ({ source, destination, permanent: false })),
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
