"use client";

import { useSyncExternalStore } from "react";
import { getToken, subscribeToken } from "./api";

/** undefined = ainda nao hidratou no navegador; null = sem login; string = logada. */
export function useToken(): string | null | undefined {
  return useSyncExternalStore(subscribeToken, getToken, () => undefined);
}
