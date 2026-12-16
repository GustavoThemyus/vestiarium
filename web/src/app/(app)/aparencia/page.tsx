"use client";

import { CabecalhoTela, CLASSE_CARTAO } from "@/components/ui";
import { IconeCheck } from "@/components/icones";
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
          <div role="radiogroup" aria-label="Tema" className="grid grid-cols-3 gap-2">
            {TEMAS.map((t) => {
              const ativo = tema === t.valor;
              return (
                <button
                  key={t.valor}
                  type="button"
                  role="radio"
                  aria-checked={ativo}
                  onClick={() => salvarTema(t.valor)}
                  className={`flex min-h-20 flex-col items-center justify-center gap-0.5 rounded-2xl border px-2 text-center transition-colors ${
                    ativo ? "border-vinho bg-vinho text-sobre-vinho" : "border-linha bg-cartao text-tinta"
                  }`}
                >
                  <span className="text-[15px] font-medium">{t.rotulo}</span>
                  <span className={`text-[11px] leading-tight ${ativo ? "opacity-80" : "text-tinta/55"}`}>{t.ajuda}</span>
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
                  className={`relative flex flex-col items-center gap-2 rounded-2xl border p-4 transition-colors ${
                    ativo ? "border-vinho" : "border-linha"
                  }`}
                >
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={`/icones/${i.valor}/icon-192.png`}
                    alt=""
                    width={96}
                    height={96}
                    className="h-24 w-24 rounded-[1.4rem] border border-linha"
                  />
                  <span className="text-[15px]">{i.rotulo}</span>
                  {ativo && (
                    <span className="absolute right-2 top-2 flex h-6 w-6 items-center justify-center rounded-full bg-vinho text-sobre-vinho">
                      <IconeCheck width={14} height={14} />
                    </span>
                  )}
                </button>
              );
            })}
          </div>
          <div className="flex flex-col gap-2 text-xs leading-relaxed text-tinta/65">
            <p>
              A escolha vale na hora de <strong className="font-medium">adicionar o app à tela inicial</strong>, pelo navegador ou
              pela opção de instalar. O sistema lê o ícone nesse momento.
            </p>
            <p>
              Para trocar um app que já está na tela inicial: escolha aqui, remova o ícone antigo e adicione de novo (no
              iPhone, Safari, Compartilhar, Adicionar à Tela de Início). No Android, o Chrome pode atualizar o ícone sozinho
              depois de alguns dias e pedir sua confirmação.
            </p>
          </div>
        </section>
      </div>
    </>
  );
}
