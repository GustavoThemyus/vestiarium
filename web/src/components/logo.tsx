import { V_HEIGHT, V_PATH, V_WIDTH } from "./logo-data";

/** O V da marca, sem aro: contorno fechado em cima e vão aberto por dentro. Pinta com a cor do texto (acompanha o tema). */
export function LogoV({ className = "" }: { className?: string }) {
  return (
    <svg role="img" aria-label="Vestiarium" viewBox={`0 0 ${V_WIDTH} ${V_HEIGHT}`} fill="currentColor" className={className}>
      <path d={V_PATH} fillRule="evenodd" />
    </svg>
  );
}
