/**
 * Exit animations. React removes the screen or sheet from the document right away; so it can "go back where it
 * came from", a still copy (a ghost, no interaction) makes the return trip over what is already underneath and
 * then disappears.
 */

const reducedMotion = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const EASING = "cubic-bezier(0.4, 0, 0.6, 1)";

/** The bottom sheet slides back down and the dark backdrop clears. Takes the element React just removed. */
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

/**
 * When tapping back: the internal screen leaves to the right and the previous one is already there underneath.
 */
export function leaveScreen() {
  const screen = document.querySelector<HTMLElement>("[data-screen]");
  if (!screen || reducedMotion()) return;
  const root = document.documentElement;
  const ghost = document.createElement("div");
  ghost.setAttribute("data-overlay", "");
  ghost.setAttribute("aria-hidden", "true");
  ghost.inert = true;
  // z-20: above the new header and below the tab bar
  ghost.className = "pointer-events-none fixed inset-0 z-20 overflow-hidden bg-cream shadow-[-8px_0_24px_rgb(0_0_0/0.10)]";
  const copy = screen.cloneNode(true) as HTMLElement;
  copy.removeAttribute("data-screen");
  copy.classList.remove("tab-enter", "page-enter");
  ghost.appendChild(copy);
  document.body.appendChild(ghost);
  ghost.scrollTop = window.scrollY; // keeps what was on screen, with the header pinned at the top
  root.dataset.returning = "";
  ghost.animate([{ transform: "translateX(0)" }, { transform: "translateX(100%)" }], {
    // same duration and curve as the entrance (.page-enter): a slow start reads as a slower screen
    duration: 320,
    easing: "cubic-bezier(0.2, 0.8, 0.2, 1)",
    fill: "forwards",
  });
  window.setTimeout(() => ghost.remove(), 330);
  window.setTimeout(() => {
    document.querySelector("[data-screen]")?.classList.remove("tab-enter", "page-enter");
    delete root.dataset.returning;
  }, 500);
}
