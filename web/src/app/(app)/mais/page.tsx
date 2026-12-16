"use client";

import Link from "next/link";
import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { setToken } from "@/lib/api";
import { sairDaConta } from "@/lib/contas";
import { useConta } from "@/lib/queries";
import { Avatar } from "@/components/avatar";
import { Botao, CabecalhoTela, CLASSE_CARTAO } from "@/components/ui";
import { IconeSair, IconeSeta } from "@/components/icones";

const USO = [
  { href: "/looks", rotulo: "Meus looks", ajuda: "Looks salvos e favoritos" },
  { href: "/estatisticas", rotulo: "Uso das peças", ajuda: "Mais usadas, último uso e nunca usadas" },
  { href: "/preferencias", rotulo: "Seu gosto de cores", ajuda: "O que combina, o que não, e o que o app aprendeu" },
];

const CONFIGURACAO = [
  { href: "/conta", rotulo: "Conta", ajuda: "Foto de perfil, nome, senha e trocar de conta" },
  { href: "/aparencia", rotulo: "Aparência", ajuda: "Modo escuro e ícone do app" },
];

const ITENS = [
  { href: "/catalogos/categorias", rotulo: "Categorias", ajuda: "Blusa, calça, blazer…" },
  { href: "/catalogos/cores", rotulo: "Cores", ajuda: "Sua paleta, com hexadecimal" },
  { href: "/catalogos/estampas", rotulo: "Estampas", ajuda: "Listrada, xadrez, floral…" },
  { href: "/catalogos/tecidos", rotulo: "Tecidos", ajuda: "Algodão, linho, malha…" },
  { href: "/catalogos/comprimentos-manga", rotulo: "Comprimentos de manga", ajuda: "Do mais curto ao mais longo" },
  { href: "/ocasioes", rotulo: "Ocasiões", ajuda: "Dress code de cada ocasião" },
];

export default function Mais() {
  const router = useRouter();
  const qc = useQueryClient();

  const conta = useConta();

  function sair() {
    if (conta.data) sairDaConta(conta.data.id);
    qc.clear();
    setToken(null);
    router.replace("/contas");
  }

  return (
    <>
      <CabecalhoTela titulo="Mais" />
      <div className="flex flex-col gap-6 px-5 py-2">
        <Link href="/conta" className={`${CLASSE_CARTAO} flex items-center gap-4 px-5 py-4 active:bg-creme`}>
          <Avatar nome={conta.data?.nome ?? ""} fotoUrl={conta.data?.fotoUrl} className="h-14 w-14 text-xl" />
          <span className="min-w-0 flex-1">
            <span className="block truncate text-lg">{conta.data?.nome ?? "Sua conta"}</span>
            <span className="block truncate text-xs text-tinta/55">{conta.data?.email ?? "Configurações da conta"}</span>
          </span>
          <IconeSeta width={20} height={20} className="shrink-0 text-tinta/35" />
        </Link>
        <Lista titulo="Configuração" itens={CONFIGURACAO} />
        <Lista titulo="Looks e uso" itens={USO} />
        <Lista titulo="Suas listas, você cria e edita" itens={ITENS} />
        <Botao variante="secundario" onClick={sair}>
          <IconeSair width={20} height={20} />
          Sair
        </Botao>
      </div>
    </>
  );
}

function Lista({ titulo, itens }: { titulo: string; itens: { href: string; rotulo: string; ajuda: string }[] }) {
  return (
        <section>
          <h2 className="mb-2 px-1 text-sm text-tinta/55">{titulo}</h2>
          <ul className={`${CLASSE_CARTAO} overflow-hidden`}>
            {itens.map((i) => (
              <li key={i.href} className="border-b border-linha/70 last:border-0">
                <Link href={i.href} className="flex min-h-[4.25rem] items-center gap-3 px-5 py-3 active:bg-creme">
                  <span className="min-w-0 flex-1">
                    <span className="block text-base">{i.rotulo}</span>
                    <span className="block truncate text-xs text-tinta/55">{i.ajuda}</span>
                  </span>
                  <IconeSeta width={20} height={20} className="shrink-0 text-tinta/35" />
                </Link>
              </li>
            ))}
          </ul>
        </section>
  );
}
