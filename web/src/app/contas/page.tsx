"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { Avatar } from "@/components/avatar";
import { LogoCompleta } from "@/components/marca";
import { IconeFechar, IconeSeta } from "@/components/icones";
import { Botao, ConfirmarExclusao } from "@/components/ui";
import { setToken } from "@/lib/api";
import { caminhoSeguro, type ContaSalva, esquecerConta, marcarAtividade, tokenValido, useContasSalvas } from "@/lib/contas";

/** Contas que já entraram neste aparelho. Aparece quando o app volta depois de um tempo parado, ou ao sair. */
export default function EscolherConta() {
  const router = useRouter();
  const contas = useContasSalvas();
  const [esquecendo, setEsquecendo] = useState<ContaSalva | null>(null);

  useEffect(() => {
    if (contas && contas.length === 0) router.replace("/login");
  }, [contas, router]);

  function entrar(c: ContaSalva) {
    if (tokenValido(c.token)) {
      setToken(c.token);
      marcarAtividade();
      router.replace(caminhoSeguro(new URLSearchParams(window.location.search).get("voltar")));
    } else {
      router.push(`/login?email=${encodeURIComponent(c.email)}`);
    }
  }

  if (!contas || contas.length === 0) return <main className="flex-1" />;

  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col gap-8 px-6 pb-[calc(1.5rem+env(safe-area-inset-bottom))] pt-[calc(3rem+env(safe-area-inset-top))]">
      <div className="flex flex-col items-center gap-3 text-center">
        <LogoCompleta className="h-44 text-vinho" />
        <h1 className="titulo-serif text-3xl">Escolha uma conta</h1>
      </div>

      <ul className="vidro overflow-hidden rounded-3xl bg-cartao">
        {contas.map((c) => (
          <li key={c.id} className="flex items-center border-b border-linha/70 last:border-0">
            <button type="button" onClick={() => entrar(c)} className="flex min-h-[4.75rem] min-w-0 flex-1 items-center gap-4 py-3 pl-5 text-left active:bg-creme">
              <Avatar nome={c.nome} fotoUrl={c.fotoUrl} className="h-12 w-12 text-lg" />
              <span className="min-w-0 flex-1">
                <span className="block truncate text-base">{c.nome}</span>
                <span className="block truncate text-xs text-tinta/55">
                  {c.email}
                  {!tokenValido(c.token) && " · pede a senha"}
                </span>
              </span>
              <IconeSeta width={20} height={20} className="shrink-0 text-tinta/35" />
            </button>
            <button
              type="button"
              aria-label={`Remover ${c.nome} deste aparelho`}
              onClick={() => setEsquecendo(c)}
              className="mr-2 flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-tinta/45 active:bg-linha/50"
            >
              <IconeFechar width={18} height={18} />
            </button>
          </li>
        ))}
      </ul>

      <Botao variante="secundario" onClick={() => router.push("/login")}>
        Entrar com outra conta
      </Botao>

      <ConfirmarExclusao
        alvo={esquecendo?.nome ?? null}
        texto="sai da lista deste aparelho. A conta continua existindo; para voltar, é só entrar com e-mail e senha."
        rotuloConfirmar="Remover"
        titulo="Remover do aparelho?"
        onFechar={() => setEsquecendo(null)}
        onConfirmar={async () => {
          if (!esquecendo) return;
          esquecerConta(esquecendo.id);
        }}
      />
    </main>
  );
}
