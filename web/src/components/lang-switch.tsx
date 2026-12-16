"use client";

import { setLang, useLang, type Lang } from "@/lib/i18n";

const OPTIONS: { value: Lang; label: string; name: string }[] = [
  { value: "pt", label: "PT", name: "Português" },
  { value: "en", label: "EN", name: "English" },
];

/** PT | EN switch. The names stay each in its own language, so they can be found whatever the current one is. */
export function LangSwitch({ className = "" }: { className?: string }) {
  const lang = useLang();
  return (
    <div role="radiogroup" aria-label="Idioma / Language" className={`inline-flex rounded-full border border-edge bg-card p-1 ${className}`}>
      {OPTIONS.map((o) => (
        <button
          key={o.value}
          type="button"
          role="radio"
          aria-checked={lang === o.value}
          aria-label={o.name}
          lang={o.value}
          onClick={() => setLang(o.value)}
          className={`min-h-9 min-w-12 rounded-full px-3 text-sm font-medium transition-colors ${
            lang === o.value ? "bg-wine text-on-wine" : "text-ink/60"
          }`}
        >
          {o.label}
        </button>
      ))}
    </div>
  );
}
