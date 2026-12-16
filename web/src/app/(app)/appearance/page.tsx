"use client";

import { ScreenHeader, CARD_CLASS, RadioMark, optionClass } from "@/components/ui";
import { saveIcon, saveTheme, useIcon, useTheme, type AppIcon, type Theme } from "@/lib/appearance";
import { useT } from "@/lib/i18n";
import { LangSwitch } from "@/components/lang-switch";

const THEMES: { value: Theme; label: string; help: string }[] = [
  { value: "sistema", label: "Automático", help: "Segue o aparelho" },
  { value: "claro", label: "Claro", help: "Fundo creme" },
  { value: "escuro", label: "Escuro", help: "Fundo vinho escuro" },
];

const ICON_OPTIONS: { value: AppIcon; label: string }[] = [
  { value: "claro", label: "Claro" },
  { value: "escuro", label: "Escuro" },
];

export default function Appearance() {
  const t = useT();
  const theme = useTheme();
  const icon = useIcon();

  return (
    <>
      <ScreenHeader title={t("Aparência")} backHref="/more" />
      <div className="flex flex-col gap-3 px-5 pb-8 pt-1">
        <section aria-label={t("Idioma")} className={`${CARD_CLASS} flex items-center justify-between gap-3 p-5`}>
          <h2 className="text-base font-medium">{t("Idioma")}</h2>
          <LangSwitch />
        </section>

        <section aria-label={t("Tema")} className={`${CARD_CLASS} flex flex-col gap-3 p-5`}>
          <h2 className="text-base font-medium">{t("Tema")}</h2>
          <div role="radiogroup" aria-label={t("Tema")} className="flex flex-col gap-2">
            {THEMES.map((option) => {
              const active = theme === option.value;
              return (
                <button
                  key={option.value}
                  type="button"
                  role="radio"
                  aria-checked={active}
                  onClick={() => saveTheme(option.value)}
                  className={`flex min-h-16 items-center gap-3 rounded-2xl border px-4 text-left transition-colors ${optionClass(active)}`}
                >
                  <span className="flex flex-1 flex-col">
                    <span className="text-[15px] font-medium">{t(option.label)}</span>
                    <span className="text-xs leading-tight text-ink/55">{t(option.help)}</span>
                  </span>
                  <RadioMark active={active} />
                </button>
              );
            })}
          </div>
        </section>

        <section aria-label={t("Ícone do app")} className={`${CARD_CLASS} flex flex-col gap-4 p-5`}>
          <h2 className="text-base font-medium">{t("Ícone do app")}</h2>
          <div role="radiogroup" aria-label={t("Ícone do app")} className="grid grid-cols-2 gap-3">
            {ICON_OPTIONS.map((i) => {
              const active = icon === i.value;
              return (
                <button
                  key={i.value}
                  type="button"
                  role="radio"
                  aria-checked={active}
                  onClick={() => saveIcon(i.value)}
                  className={`relative flex flex-col items-center gap-2 rounded-2xl border p-4 transition-colors ${optionClass(active)}`}
                >
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={`/icons/${i.value}/icon-192.png`}
                    alt=""
                    width={96}
                    height={96}
                    className="h-24 w-24 rounded-[1.4rem] border border-edge"
                  />
                  <span className="text-[15px]">{t(i.label)}</span>
                  <RadioMark active={active} className="absolute right-2.5 top-2.5" />
                </button>
              );
            })}
          </div>
          <div className="flex flex-col gap-2 rounded-2xl bg-line/60 p-4 text-sm leading-relaxed">
            <p className="font-medium">{t("O ícone que já está na tela inicial não muda sozinho.")}</p>
            <ol className="list-decimal pl-5 text-ink/75">
              <li>{t("Escolha o ícone aqui.")}</li>
              <li>{t("Apague o Vestiarium da tela inicial.")}</li>
              <li>{t("Abra o site no navegador e use “Adicionar à Tela de Início” (no iPhone, pelo botão Compartilhar do Safari).")}</li>
            </ol>
          </div>
        </section>
      </div>
    </>
  );
}
