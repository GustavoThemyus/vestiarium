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
      className="fixed inset-x-0 bottom-0 z-30 rounded-t-[1.75rem] bg-cartao pb-[env(safe-area-inset-bottom)] shadow-[0_-1px_0_var(--color-linha)]"
    >
      <ul className="mx-auto flex max-w-xl px-2">
        {ABAS.map(({ href, rotulo, Icone }) => {
          const ativa = abaAtiva === href || abaAtiva.startsWith(href + "/");
          return (
            <li key={href} className="flex-1">
              <Link
                href={href}
                aria-current={ativa ? "page" : undefined}
                className={`flex h-[4.25rem] flex-col items-center justify-center gap-1 text-[11px] ${
                  ativa ? "font-semibold text-vinho" : "text-tinta/50"
                }`}
              >
                <Icone width={24} height={24} strokeWidth={ativa ? 2 : 1.6} />
                {rotulo}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
