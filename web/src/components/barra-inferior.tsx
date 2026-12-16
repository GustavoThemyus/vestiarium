"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { IconeAgenda, IconeCabide, IconeLook, IconeMenu } from "./icones";

const ABAS = [
  { href: "/pecas", rotulo: "Peças", Icone: IconeCabide },
  { href: "/montar", rotulo: "Montar", Icone: IconeLook },
  { href: "/agenda", rotulo: "Agenda", Icone: IconeAgenda },
  { href: "/mais", rotulo: "Mais", Icone: IconeMenu },
];

export function BarraInferior() {
  const caminho = usePathname();
  // As telas de catalogo e ocasiao pertencem a aba "Mais".
  const abaAtiva = ["/catalogos", "/ocasioes", "/estatisticas", "/preferencias", "/aparencia"].some((p) => caminho.startsWith(p))
    ? "/mais"
    : caminho.startsWith("/looks")
      ? "/montar"
      : caminho;
  return (
    <nav
      aria-label="Navegação principal"
      className="fixed inset-x-3 bottom-[calc(env(safe-area-inset-bottom)+0.5rem)] z-30 mx-auto max-w-md rounded-full border border-tinta/10 bg-cartao shadow-[0_4px_16px_rgb(0_0_0/0.08)]"
    >
      <ul className="flex gap-1 p-1.5">
        {ABAS.map(({ href, rotulo, Icone }) => {
          const ativa = abaAtiva === href || abaAtiva.startsWith(href + "/");
          return (
            <li key={href} className="flex-1">
              <Link
                href={href}
                aria-current={ativa ? "page" : undefined}
                className={`flex h-14 flex-col items-center justify-center gap-1 rounded-full text-[11px] transition-colors ${
                  ativa ? "bg-tinta/[0.05] font-semibold text-tinta dark:bg-tinta/10" : "text-tinta/55"
                }`}
              >
                <Icone width={24} height={24} strokeWidth={ativa ? 2.2 : 1.6} />
                {rotulo}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
