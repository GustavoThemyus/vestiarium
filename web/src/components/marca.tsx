import { useId } from "react";
import { V_ALTURA, V_CAMINHO, V_LARGURA } from "./marca-dados";

/** Altura da faixa de luz do carregamento (em unidades do desenho do V). */
const BANDA = Math.round(V_ALTURA * 0.7);

/** O V da marca, sem aro: contorno fechado em cima e vão aberto por dentro. Pinta com a cor do texto (acompanha o tema). */
export function MarcaV({ className = "" }: { className?: string }) {
  return (
    <svg role="img" aria-label="Vestiarium" viewBox={`0 0 ${V_LARGURA} ${V_ALTURA}`} fill="currentColor" className={className}>
      <path d={V_CAMINHO} fillRule="evenodd" />
    </svg>
  );
}

/**
 * Carregamento: o próprio V. Fora da luz ele fica só com o contorno fino; uma faixa suave de luz percorre o V da ponta
 * até o topo e, por onde passa, o V se preenche. O V não muda de tamanho nem de lugar, só a luz anda.
 */
export function MarcaCarregando({ className = "" }: { className?: string }) {
  const id = useId();
  const clip = `${id}-v`;
  const luz = `${id}-luz`;
  return (
    <svg
      role="img"
      aria-label="Carregando"
      viewBox={`0 0 ${V_LARGURA} ${V_ALTURA}`}
      className={className}
      style={{ "--altura-v": `${V_ALTURA}px`, "--banda-v": `${BANDA}px` } as React.CSSProperties}
    >
      <defs>
        <clipPath id={clip}>
          <path d={V_CAMINHO} clipRule="evenodd" />
        </clipPath>
        <linearGradient id={luz} x1="0" y1="1" x2="0" y2="0">
          <stop offset="0" stopColor="currentColor" stopOpacity="0" />
          <stop offset="0.4" stopColor="currentColor" stopOpacity="1" />
          <stop offset="0.6" stopColor="currentColor" stopOpacity="1" />
          <stop offset="1" stopColor="currentColor" stopOpacity="0" />
        </linearGradient>
      </defs>
      <g clipPath={`url(#${clip})`}>
        <rect x="0" y="0" width={V_LARGURA} height={BANDA} fill={`url(#${luz})`} className="v-luz" />
      </g>
      <path
        d={V_CAMINHO}
        fillRule="evenodd"
        fill="none"
        stroke="currentColor"
        strokeWidth={1.25}
        strokeLinejoin="round"
        vectorEffect="non-scaling-stroke"
      />
    </svg>
  );
}

/** A logo completa (arara, aro e V): só para o ícone e para a tela de escolher a conta. */
export function LogoCompleta({ className = "" }: { className?: string }) {
  return <span role="img" aria-label="Vestiarium" className={`logo-completa ${className}`} />;
}
