"use client";

import { UserPlus } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { Avatar } from "@/components/avatar";
import { LogoV } from "@/components/logo";
import { CloseIcon, ArrowIcon } from "@/components/icons";
import { Button, ConfirmDelete } from "@/components/ui";
import { setToken } from "@/lib/api";
import { safePath, type SavedAccount, forgetAccount, markActivity, isTokenValid, useSavedAccounts } from "@/lib/accounts";
import { useT } from "@/lib/i18n";
import { LangSwitch } from "@/components/lang-switch";

/**
 * Accounts that have signed in on this device. Shown when the app comes back after being idle, or on sign out.
 */
export default function ChooseAccount() {
  const t = useT();
  const router = useRouter();
  const accounts = useSavedAccounts();
  const [forgetting, setForgetting] = useState<SavedAccount | null>(null);

  useEffect(() => {
    if (accounts && accounts.length === 0) router.replace("/login");
  }, [accounts, router]);

  function signIn(c: SavedAccount) {
    if (isTokenValid(c.token)) {
      setToken(c.token);
      markActivity();
      router.replace(safePath(new URLSearchParams(window.location.search).get("backHref")));
    } else {
      router.push(`/login?email=${encodeURIComponent(c.email)}`);
    }
  }

  if (!accounts || accounts.length === 0) return <main className="flex-1" />;

  return (
    <main className="relative mx-auto flex w-full max-w-md flex-1 flex-col gap-8 px-6 pb-[calc(1.5rem+env(safe-area-inset-bottom))] pt-[calc(3rem+env(safe-area-inset-top))]">
      <LangSwitch className="absolute right-4 top-[calc(0.75rem+env(safe-area-inset-top))]" />
      <div className="flex flex-col items-center gap-3 text-center">
        <LogoV className="h-24 w-auto text-wine" />
        <h1 className="title-serif text-3xl">{t("Escolha uma conta")}</h1>
      </div>

      <ul className="glass overflow-hidden rounded-3xl bg-card">
        {accounts.map((c) => (
          <li key={c.id} className="flex items-center border-b border-line/70 last:border-0">
            <button type="button" onClick={() => signIn(c)} className="flex min-h-[4.75rem] min-w-0 flex-1 items-center gap-4 py-3 pl-5 text-left active:bg-cream">
              <Avatar name={c.name} photoUrl={c.photoUrl} className="h-12 w-12 text-lg" />
              <span className="min-w-0 flex-1">
                <span className="block truncate text-base">{c.name}</span>
                <span className="block truncate text-xs text-ink/55">
                  {c.email}
                  {!isTokenValid(c.token) && " · pede a senha"}
                </span>
              </span>
              <ArrowIcon width={20} height={20} className="shrink-0 text-ink/35" />
            </button>
            <button
              type="button"
              aria-label={t("Remover {0} deste aparelho", c.name)}
              onClick={() => setForgetting(c)}
              className="mr-2 flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-ink/45 active:bg-line/50"
            >
              <CloseIcon width={18} height={18} />
            </button>
          </li>
        ))}
      </ul>

      <Button variant="secondary" onClick={() => router.push("/login")}>
        <UserPlus />
        {t("Entrar com outra conta")}
      </Button>

      <ConfirmDelete
        target={forgetting?.name ?? null}
        text={t("sai da lista deste aparelho. A conta continua existindo; para voltar, é só entrar com e-mail e senha.")}
        confirmLabel={t("Remover")}
        title={t("Remover do aparelho?")}
        onClose={() => setForgetting(null)}
        onConfirm={async () => {
          if (!forgetting) return;
          forgetAccount(forgetting.id);
        }}
      />
    </main>
  );
}
