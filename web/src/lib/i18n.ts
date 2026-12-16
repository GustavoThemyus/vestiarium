"use client";

import { useSyncExternalStore } from "react";
import { EN } from "./en";

/**
 * Interface language. The Portuguese text is the key: in English it is looked up in {@link EN}, and a text without a
 * translation shows as written. The choice stays on the device.
 */
export type Lang = "pt" | "en";

export const LANG_KEY = "vestiarium.lang";
const CHANGE_EVENT = "vestiarium:lang";

export function readLang(): Lang {
  try {
    return localStorage.getItem(LANG_KEY) === "en" ? "en" : "pt";
  } catch {
    return "pt";
  }
}

export const localeOf = (lang: Lang) => (lang === "en" ? "en-US" : "pt-BR");

export function setLang(lang: Lang) {
  try {
    localStorage.setItem(LANG_KEY, lang);
  } catch {
    /* private mode */
  }
  document.documentElement.lang = localeOf(lang);
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

/** Translates and fills {0}, {1}... with the arguments. */
export function translate(lang: Lang, text: string, ...args: (string | number)[]): string {
  const template = lang === "en" ? (EN[text] ?? text) : text;
  return args.reduce<string>((out, arg, i) => out.replaceAll(`{${i}}`, String(arg)), template);
}

/** For code that runs outside a render (request errors, image processing). */
export const tr = (text: string, ...args: (string | number)[]) => translate(readLang(), text, ...args);

function subscribe(notice: () => void) {
  window.addEventListener(CHANGE_EVENT, notice);
  window.addEventListener("storage", notice);
  return () => {
    window.removeEventListener(CHANGE_EVENT, notice);
    window.removeEventListener("storage", notice);
  };
}

export function useLang(): Lang {
  return useSyncExternalStore(subscribe, readLang, () => "pt" as const);
}

/** The translator of the current language; screens re-render when the language changes. */
export function useT() {
  const lang = useLang();
  return (text: string, ...args: (string | number)[]) => translate(lang, text, ...args);
}
