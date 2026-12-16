import { useId } from "react";
import { V_ALTURA, V_CAMINHO, V_LARGURA, V_VAO } from "./marca-dados";

/** O V da marca, sem aro: contorno fechado em cima e vão aberto por dentro. Pinta com a cor do texto (acompanha o tema). */
export function MarcaV({ className = "" }: { className?: string }) {
  return (
    <svg role="img" aria-label="Vestiarium" viewBox={`0 0 ${V_LARGURA} ${V_ALTURA}`} fill="currentColor" className={className}>
      <path d={V_CAMINHO} fillRule="evenodd" />
    </svg>
  );
}

/**
 * Carregamento: o vão do V é um recipiente e uma luz suave sobe de dentro da ponta até o topo, desacelera,
 * e se dissolve para recomeçar. O contorno do V não mexe; só o miolo respira.
 */
export function MarcaCarregando({ className = "" }: { className?: string }) {
  const id = useId();
  const clip = `${id}-vao`;
  const brilho = `${id}-brilho`;
  return (
    <svg
      role="img"
      aria-label="Carregando"
      viewBox={`0 0 ${V_LARGURA} ${V_ALTURA}`}
      className={className}
      style={{ "--altura-v": `${V_ALTURA}px` } as React.CSSProperties}
    >
      <defs>
        <clipPath id={clip}>
          <path d={V_VAO} />
        </clipPath>
        <linearGradient id={brilho} x1="0" y1="1" x2="0" y2="0">
          <stop offset="0" stopColor="currentColor" stopOpacity="1" />
          <stop offset="0.8" stopColor="currentColor" stopOpacity="0.85" />
          <stop offset="1" stopColor="currentColor" stopOpacity="0" />
        </linearGradient>
      </defs>
      <path d={V_CAMINHO} fillRule="evenodd" fill="currentColor" />
      <path d={V_VAO} fill="currentColor" fillOpacity={0.14} />
      <g clipPath={`url(#${clip})`} className="v-enche-grupo">
        <rect x="0" y="0" width={V_LARGURA} height={V_ALTURA * 1.35} fill={`url(#${brilho})`} className="v-enche" />
      </g>
    </svg>
  );
}

/** A logo completa (arara, aro e V): só para o ícone e para a tela de escolher a conta. */
export function LogoCompleta({ className = "" }: { className?: string }) {
  return <span role="img" aria-label="Vestiarium" className={`logo-completa ${className}`} />;
}
