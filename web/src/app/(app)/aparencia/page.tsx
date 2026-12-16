"use client";

import { CabecalhoTela, CLASSE_CARTAO, IndicadorRadio, classeOpcao } from "@/components/ui";
import { salvarIcone, salvarTema, useIcone, useTema, type IconeApp, type Tema } from "@/lib/aparencia";

const TEMAS: { valor: Tema; rotulo: string; ajuda: string }[] = [
  { valor: "sistema", rotulo: "Automático", ajuda: "Segue o aparelho" },
  { valor: "claro", rotulo: "Claro", ajuda: "Fundo creme" },
  { valor: "escuro", rotulo: "Escuro", ajuda: "Fundo vinho escuro" },
];

const ICONES: { valor: IconeApp; rotulo: string }[] = [
  { valor: "claro", rotulo: "Claro" },
  { valor: "escuro", rotulo: "Escuro" },
];

export default function Aparencia() {
  const tema = useTema();
  const icone = useIcone();

  return (
    <>
      <CabecalhoTela titulo="Aparência" voltar="/mais" />
      <div className="flex flex-col gap-3 px-5 pb-8 pt-1">
        <section aria-label="Tema" className={`${CLASSE_CARTAO} flex flex-col gap-3 p-5`}>
          <h2 className="text-base font-medium">Tema</h2>
          <div role="radiogroup" aria-label="Tema" className="flex flex-col gap-2">
            {TEMAS.map((t) => {
              const ativo = tema === t.valor;
              return (
                <button
                  key={t.valor}
                  type="button"
                  role="radio"
                  aria-checked={ativo}
                  onClick={() => salvarTema(t.valor)}
                  className={`flex min-h-16 items-center gap-3 rounded-2xl border px-4 text-left transition-colors ${classeOpcao(ativo)}`}
                >
                  <span className="flex flex-1 flex-col">
                    <span className="text-[15px] font-medium">{t.rotulo}</span>
                    <span className="text-xs leading-tight text-tinta/55">{t.ajuda}</span>
                  </span>
                  <IndicadorRadio ativo={ativo} />
                </button>
              );
            })}
          </div>
        </section>

        <section aria-label="Ícone do app" className={`${CLASSE_CARTAO} flex flex-col gap-4 p-5`}>
          <h2 className="text-base font-medium">Ícone do app</h2>
          <div role="radiogroup" aria-label="Ícone do app" className="grid grid-cols-2 gap-3">
            {ICONES.map((i) => {
              const ativo = icone === i.valor;
              return (
                <button
                  key={i.valor}
                  type="button"
                  role="radio"
                  aria-checked={ativo}
                  onClick={() => salvarIcone(i.valor)}
                  className={`relative flex flex-col items-center gap-2 rounded-2xl border p-4 transition-colors ${classeOpcao(ativo)}`}
                >
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={`/icones/${i.valor}/icon-192.png`}
                    alt=""
                    width={96}
                    height={96}
                    className="h-24 w-24 rounded-[1.4rem] border border-borda"
                  />
                  <span className="text-[15px]">{i.rotulo}</span>
                  <IndicadorRadio ativo={ativo} className="absolute right-2.5 top-2.5" />
                </button>
              );
            })}
          </div>
          <div className="flex flex-col gap-2 rounded-2xl bg-linha/60 p-4 text-sm leading-relaxed">
            <p className="font-medium">O ícone que já está na tela inicial não muda sozinho.</p>
            <ol className="list-decimal pl-5 text-tinta/75">
              <li>Escolha o ícone aqui.</li>
              <li>Apague o Vestiarium da tela inicial.</li>
              <li>Abra o site no navegador e use “Adicionar à Tela de Início” (no iPhone, pelo botão Compartilhar do Safari).</li>
            </ol>
          </div>
        </section>
      </div>
    </>
  );
}
