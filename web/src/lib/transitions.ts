/**
 * Animações de saída. O React tira a tela ou a folha do documento na hora; para ela "voltar de onde veio", uma cópia
 * parada (um fantasma, sem interação) faz o caminho de volta por cima do que já está embaixo e depois some.
 */

const reducedMotion = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const EASING = "cubic-bezier(0.4, 0, 0.6, 1)";

/** A folha de baixo desce de volta e o fundo escuro clareia. Recebe o elemento que o React acabou de remover. */
export function closeSheet(removed: HTMLElement, scrollPosition: number) {
  if (reducedMotion()) return;
  const ghost = removed.cloneNode(true) as HTMLElement;
  const panel = ghost.firstElementChild as HTMLElement | null;
  if (!panel) return;
  ghost.classList.remove("sheet-backdrop");
  panel.classList.remove("sheet-panel");
  ghost.inert = true;
  ghost.setAttribute("aria-hidden", "true");
  ghost.style.pointerEvents = "none";
  document.body.appendChild(ghost);
  panel.scrollTop = scrollPosition;
  const options: KeyframeAnimationOptions = { duration: 230, easing: EASING, fill: "forwards" };
  ghost.animate([{ backgroundColor: getComputedStyle(ghost).backgroundColor }, { backgroundColor: "transparent" }], options);
  panel.animate([{ transform: "translateY(0)" }, { transform: "translateY(100%)" }], options);
  window.setTimeout(() => ghost.remove(), 240);
}

/** Ao tocar em voltar: a tela interna sai para a direita e a anterior aparece parada por baixo. */
export function leaveScreen() {
  const screen = document.querySelector<HTMLElement>("[data-screen]");
  if (!screen || reducedMotion()) return;
  const root = document.documentElement;
  const ghost = document.createElement("div");
  ghost.setAttribute("data-overlay", "");
  ghost.setAttribute("aria-hidden", "true");
  ghost.inert = true;
  // z-20: por cima do cabeçalho novo e por baixo da barra de abas
  ghost.className = "pointer-events-none fixed inset-0 z-20 overflow-hidden bg-cream shadow-[-8px_0_24px_rgb(0_0_0/0.10)]";
  const copy = screen.cloneNode(true) as HTMLElement;
  copy.removeAttribute("data-screen");
  copy.classList.remove("tab-enter", "page-enter");
  ghost.appendChild(copy);
  document.body.appendChild(ghost);
  ghost.scrollTop = window.scrollY; // mantém o que estava na tela, com o cabeçalho preso no topo
  root.dataset.returning = "";
  ghost.animate([{ transform: "translateX(0)" }, { transform: "translateX(100%)" }], {
    duration: 230,
    easing: EASING,
    fill: "forwards",
  });
  window.setTimeout(() => ghost.remove(), 240);
  window.setTimeout(() => {
    document.querySelector("[data-screen]")?.classList.remove("tab-enter", "page-enter");
    delete root.dataset.returning;
  }, 500);
}
