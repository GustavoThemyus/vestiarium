"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect } from "react";
import { useToken } from "@/lib/auth";
import { AWAY_MS, readAccounts, markActivity, registerAccount, hasAccounts, idleDuration } from "@/lib/accounts";
import { useAccount } from "@/lib/queries";
import { BottomBar } from "@/components/bottom-bar";
import { Loading } from "@/components/ui";

export default function AppLayout({ children }: { children: React.ReactNode }) {
  const token = useToken();
  const router = useRouter();
  const path = usePathname();
  const account = useAccount(Boolean(token));

  useEffect(() => {
    // sem login: se este aparelho ja conhece contas, mostra a lista; senao, o login
    if (token === null) router.replace(hasAccounts() ? "/accounts" : "/login");
  }, [token, router]);

  // lembra a conta neste aparelho (e o token dela) para a tela de escolher conta
  useEffect(() => {
    if (token && account.data) registerAccount(account.data, token);
  }, [token, account.data]);

  // depois de um tempo sem usar o app, ao voltar aparece a escolha de conta
  useEffect(() => {
    if (!token) return;
    function checkIdle() {
      const idleTime = idleDuration();
      if (idleTime !== null && idleTime > AWAY_MS && readAccounts().length > 0) {
        router.replace(`/accounts?back=${encodeURIComponent(path + window.location.search)}`);
      } else {
        markActivity();
      }
    }
    checkIdle();

    let last = Date.now();
    const onActivity = () => {
      if (Date.now() - last > 15_000) {
        last = Date.now();
        markActivity();
      }
    };
    const onVisibilityChange = () => (document.visibilityState === "visible" ? checkIdle() : markActivity());
    document.addEventListener("visibilitychange", onVisibilityChange);
    window.addEventListener("pagehide", markActivity);
    window.addEventListener("pointerdown", onActivity);
    window.addEventListener("keydown", onActivity);
    return () => {
      document.removeEventListener("visibilitychange", onVisibilityChange);
      window.removeEventListener("pagehide", markActivity);
      window.removeEventListener("pointerdown", onActivity);
      window.removeEventListener("keydown", onActivity);
    };
    // so depende do login: trocar de tela nao deve reiniciar a conferencia
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token]);

  if (!token) return <Loading type="screen" />;

  // as quatro abas surgem subindo de leve; as telas internas entram puxando do lado
  const animationClass = ["/pieces", "/build", "/schedule", "/more"].includes(path) ? "tab-enter" : "page-enter";

  return (
    <>
      {/* overflow-x-clip: a tela que entra do lado não pode alargar a página (e, sem virar rolagem, não quebra o sticky) */}
      <div className="flex w-full flex-1 flex-col overflow-x-clip">
        <div
          key={path}
          data-screen
          // a animação vale só para a chegada: depois sai, para o conteúdo que carrega depois não repetir o movimento
          onAnimationEnd={(e) => {
            if (e.animationName.startsWith("entra-")) e.currentTarget.classList.remove(animationClass);
          }}
          className={`${animationClass} mx-auto flex w-full max-w-xl flex-1 flex-col pb-(--bar)`}>
          {children}
        </div>
      </div>
      <BottomBar />
    </>
  );
}
