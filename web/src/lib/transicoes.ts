/**
 * Animações de saída. O React tira a tela ou a folha do documento na hora; para ela "voltar de onde veio", uma cópia
 * parada (um fantasma, sem interação) faz o caminho de volta por cima do que já está embaixo e depois some.
 */

const semMovimento = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const CURVA = "cubic-bezier(0.4, 0, 0.6, 1)";

/** A folha de baixo desce de volta e o fundo escuro clareia. Recebe o elemento que o React acabou de remover. */
export function fecharFolha(removida: HTMLElement, rolagem: number) {
  if (semMovimento()) return;
  const fantasma = removida.cloneNode(true) as HTMLElement;
  const painel = fantasma.firstElementChild as HTMLElement | null;
  if (!painel) return;
  fantasma.classList.remove("folha-fundo");
  painel.classList.remove("folha-painel");
  fantasma.inert = true;
  fantasma.setAttribute("aria-hidden", "true");
  fantasma.style.pointerEvents = "none";
  document.body.appendChild(fantasma);
  painel.scrollTop = rolagem;
  const opcoes: KeyframeAnimationOptions = { duration: 230, easing: CURVA, fill: "forwards" };
  fantasma.animate([{ backgroundColor: getComputedStyle(fantasma).backgroundColor }, { backgroundColor: "transparent" }], opcoes);
  painel.animate([{ transform: "translateY(0)" }, { transform: "translateY(100%)" }], opcoes);
  window.setTimeout(() => fantasma.remove(), 240);
}

/** Ao tocar em voltar: a tela interna sai para a direita e a anterior aparece parada por baixo. */
export function sairDaTela() {
  const tela = document.querySelector<HTMLElement>("[data-tela]");
  if (!tela || semMovimento()) return;
  const raiz = document.documentElement;
  const fantasma = document.createElement("div");
  fantasma.setAttribute("data-folha", "");
  fantasma.setAttribute("aria-hidden", "true");
  fantasma.inert = true;
  // z-20: por cima do cabeçalho novo e por baixo da barra de abas
  fantasma.className = "pointer-events-none fixed inset-0 z-20 overflow-hidden bg-creme shadow-[-8px_0_24px_rgb(0_0_0/0.10)]";
  const copia = tela.cloneNode(true) as HTMLElement;
  copia.removeAttribute("data-tela");
  copia.classList.remove("entra-aba", "entra-interna");
  fantasma.appendChild(copia);
  document.body.appendChild(fantasma);
  fantasma.scrollTop = window.scrollY; // mantém o que estava na tela, com o cabeçalho preso no topo
  raiz.dataset.voltando = "";
  fantasma.animate([{ transform: "translateX(0)" }, { transform: "translateX(100%)" }], {
    duration: 230,
    easing: CURVA,
    fill: "forwards",
  });
  window.setTimeout(() => fantasma.remove(), 240);
  window.setTimeout(() => {
    document.querySelector("[data-tela]")?.classList.remove("entra-aba", "entra-interna");
    delete raiz.dataset.voltando;
  }, 500);
}
