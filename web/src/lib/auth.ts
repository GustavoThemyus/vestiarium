"use client";

import { useSyncExternalStore } from "react";
import { getToken, subscribeToken } from "./api";

/** undefined = not hydrated in the browser yet; null = not logged in; string = logged in. */
export function useToken(): string | null | undefined {
  return useSyncExternalStore(subscribeToken, getToken, () => undefined);
}
