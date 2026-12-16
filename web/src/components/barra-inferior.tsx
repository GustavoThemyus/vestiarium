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
  const ehAtiva = (href: string) => abaAtiva === href || abaAtiva.startsWith(href + "/");
  const posicao = ABAS.findIndex(({ href }) => ehAtiva(href));
  return (
    <nav
      aria-label="Navegação principal"
      className="fixed inset-x-3 bottom-[calc(env(safe-area-inset-bottom)+0.5rem)] z-30 mx-auto max-w-md rounded-full border border-tinta/10 bg-cartao shadow-[0_4px_16px_rgb(0_0_0/0.08)]"
    >
      <ul className="relative flex p-1.5">
        {/* o destaque é um só e desliza até a aba escolhida */}
        {posicao >= 0 && (
          <li
            aria-hidden
            className="absolute inset-y-1.5 left-1.5 w-[calc((100%-0.75rem)/4)] rounded-full bg-tinta/[0.05] transition-transform duration-300 ease-[cubic-bezier(0.3,1.2,0.4,1)] motion-reduce:transition-none dark:bg-tinta/10"
            style={{ transform: `translateX(${posicao * 100}%)` }}
          />
        )}
        {ABAS.map(({ href, rotulo, Icone }) => {
          const ativa = ehAtiva(href);
          return (
            <li key={href} className="relative flex-1">
              <Link
                href={href}
                aria-current={ativa ? "page" : undefined}
                className={`flex h-14 flex-col items-center justify-center gap-1 rounded-full text-[11px] transition-colors ${
                  ativa ? "font-semibold text-tinta" : "text-tinta/55"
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
