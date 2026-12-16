import { V_ALTURA, V_CAMINHO, V_LARGURA } from "./marca-dados";

/** O V da marca, sem aro: contorno fechado em cima e vão aberto por dentro. Pinta com a cor do texto (acompanha o tema). */
export function MarcaV({ className = "" }: { className?: string }) {
  return (
    <svg role="img" aria-label="Vestiarium" viewBox={`0 0 ${V_LARGURA} ${V_ALTURA}`} fill="currentColor" className={className}>
      <path d={V_CAMINHO} fillRule="evenodd" />
    </svg>
  );
}
