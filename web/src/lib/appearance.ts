"use client";

import { useSyncExternalStore } from "react";

/**
 * Appearance: theme (light, dark or the device's) and which icon to use when adding the app to the home screen.
 * Stays on the device only (localStorage). The theme applies at once; the icon only applies the next time the
 * app is added to the home screen, because the system reads the icon at install time.
 */
export type Theme = "claro" | "escuro" | "sistema";
export type AppIcon = "claro" | "escuro";

const THEME_KEY = "vestiarium.tema";
const ICON_KEY = "vestiarium.icone";
const THEME_BAR_COLOR = { claro: "#3f0714", escuro: "#0c0305" } as const;

/** Runs in <head>, before paint, so the screen does not flash light before turning dark. */
export const THEME_SCRIPT = `(function(){try{var t=localStorage.getItem('${THEME_KEY}')||'claro';var e=t==='escuro'||(t==='sistema'&&matchMedia('(prefers-color-scheme: dark)').matches);if(e)document.documentElement.classList.add('dark');if(localStorage.getItem('vestiarium.lang')==='en')document.documentElement.lang='en-US'}catch(_){}})()`;

function read<T extends string>(key: string, validOnes: readonly T[], standard: T): T {
  try {
    const v = localStorage.getItem(key);
    return validOnes.includes(v as T) ? (v as T) : standard;
  } catch {
    return standard;
  }
}

const CHANGE_EVENT = "vestiarium:aparencia";

function subscribe(notice: () => void) {
  window.addEventListener(CHANGE_EVENT, notice);
  window.addEventListener("storage", notice); // another tab changed it
  return () => {
    window.removeEventListener(CHANGE_EVENT, notice);
    window.removeEventListener("storage", notice);
  };
}

export const readTheme = (): Theme => read(THEME_KEY, ["claro", "escuro", "sistema"], "claro");
export const readIcon = (): AppIcon => read(ICON_KEY, ["claro", "escuro"], "claro");

export function effectiveTheme(theme: Theme): "claro" | "escuro" {
  if (theme !== "sistema") return theme;
  return window.matchMedia("(prefers-color-scheme: dark)").matches ? "escuro" : "claro";
}

export function applyTheme(theme: Theme) {
  const effectiveValue = effectiveTheme(theme);
  document.documentElement.classList.toggle("dark", effectiveValue === "escuro");
  document.querySelectorAll('meta[name="theme-color"]').forEach((m) => m.setAttribute("content", THEME_BAR_COLOR[effectiveValue]));
}

export function saveTheme(theme: Theme) {
  try {
    localStorage.setItem(THEME_KEY, theme);
  } catch {
    /* private mode: applies only to this visit */
  }
  applyTheme(theme);
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

/** Points manifest, tab icon and home screen icon (iPhone) to the chosen artwork. */
export function applyIcon(icon: AppIcon) {
  const dark = icon === "escuro";
  document.querySelectorAll<HTMLLinkElement>('link[rel="manifest"]').forEach((l) => {
    l.href = dark ? "/manifest.webmanifest?i=escuro" : "/manifest.webmanifest";
  });
  document.querySelectorAll<HTMLLinkElement>('link[rel~="apple-touch-icon"]').forEach((l) => {
    l.href = `/icons/${icon}/apple-180.png`;
  });
  document.querySelectorAll<HTMLLinkElement>('link[rel~="icon"]').forEach((l) => {
    l.href = dark ? "/icons/escuro/icon-192.png" : "/favicon.ico";
    l.type = dark ? "image/png" : "image/x-icon";
  });
}

export function saveIcon(icon: AppIcon) {
  try {
    localStorage.setItem(ICON_KEY, icon);
  } catch {
    /* private mode */
  }
  applyIcon(icon);
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

export const useTheme = () => useSyncExternalStore(subscribe, readTheme, () => "claro" as Theme);
export const useIcon = () => useSyncExternalStore(subscribe, readIcon, () => "claro" as AppIcon);
