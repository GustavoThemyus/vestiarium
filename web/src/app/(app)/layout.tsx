"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect } from "react";
import { useToken } from "@/lib/auth";
import { AUSENCIA_MS, lerContas, marcarAtividade, registrarConta, temContas, tempoSemUso } from "@/lib/contas";
import { useConta } from "@/lib/queries";
import { BarraInferior } from "@/components/barra-inferior";
import { Carregando } from "@/components/ui";

export default function LayoutApp({ children }: { children: React.ReactNode }) {
  const token = useToken();
  const router = useRouter();
  const caminho = usePathname();
  const conta = useConta(Boolean(token));

  useEffect(() => {
    // sem login: se este aparelho ja conhece contas, mostra a lista; senao, o login
    if (token === null) router.replace(temContas() ? "/contas" : "/login");
  }, [token, router]);

  // lembra a conta neste aparelho (e o token dela) para a tela de escolher conta
  useEffect(() => {
    if (token && conta.data) registrarConta(conta.data, token);
  }, [token, conta.data]);

  // depois de um tempo sem usar o app, ao voltar aparece a escolha de conta
  useEffect(() => {
    if (!token) return;
    function conferir() {
      const parado = tempoSemUso();
      if (parado !== null && parado > AUSENCIA_MS && lerContas().length > 0) {
        router.replace(`/contas?voltar=${encodeURIComponent(caminho + window.location.search)}`);
      } else {
        marcarAtividade();
      }
    }
    conferir();

    let ultimo = Date.now();
    const aoUsar = () => {
      if (Date.now() - ultimo > 15_000) {
        ultimo = Date.now();
        marcarAtividade();
      }
    };
    const aoMudarVisibilidade = () => (document.visibilityState === "visible" ? conferir() : marcarAtividade());
    document.addEventListener("visibilitychange", aoMudarVisibilidade);
    window.addEventListener("pagehide", marcarAtividade);
    window.addEventListener("pointerdown", aoUsar);
    window.addEventListener("keydown", aoUsar);
    return () => {
      document.removeEventListener("visibilitychange", aoMudarVisibilidade);
      window.removeEventListener("pagehide", marcarAtividade);
      window.removeEventListener("pointerdown", aoUsar);
      window.removeEventListener("keydown", aoUsar);
    };
    // so depende do login: trocar de tela nao deve reiniciar a conferencia
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token]);

  if (!token) return <Carregando tipo="tela" />;

  // as quatro abas surgem subindo de leve; as telas internas entram puxando do lado
  const animacao = ["/pecas", "/montar", "/agenda", "/mais"].includes(caminho) ? "entra-aba" : "entra-interna";

  return (
    <>
      {/* overflow-x-clip: a tela que entra do lado não pode alargar a página (e, sem virar rolagem, não quebra o sticky) */}
      <div className="flex w-full flex-1 flex-col overflow-x-clip">
        <div
          key={caminho}
          data-tela
          // a animação vale só para a chegada: depois sai, para o conteúdo que carrega depois não repetir o movimento
          onAnimationEnd={(e) => {
            if (e.animationName.startsWith("entra-")) e.currentTarget.classList.remove(animacao);
          }}
          className={`${animacao} mx-auto flex w-full max-w-xl flex-1 flex-col pb-(--barra)`}>
          {children}
        </div>
      </div>
      <BarraInferior />
    </>
  );
}
