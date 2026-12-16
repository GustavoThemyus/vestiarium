import { V_ALTURA, V_CAMINHO, V_LARGURA } from "./marca-dados";

/** O V da marca, sem aro, com o topo cheio. Pinta com a cor do texto, então acompanha o tema. */
export function MarcaV({ className = "" }: { className?: string }) {
  return (
    <svg role="img" aria-label="Vestiarium" viewBox={`0 0 ${V_LARGURA} ${V_ALTURA}`} fill="currentColor" className={className}>
      <path d={V_CAMINHO} />
    </svg>
  );
}

/**
 * O V como carregamento: o contorno fica fraco e um traço claro percorre ele sem parar.
 * `pathLength=100` deixa o tamanho do traço independente do tamanho da tela.
 */
export function MarcaCarregando({ className = "" }: { className?: string }) {
  const folga = 36; // o traço é grosso e sairia cortado nas pontas do V
  return (
    <svg
      role="img"
      aria-label="Carregando"
      viewBox={`${-folga} ${-folga} ${V_LARGURA + folga * 2} ${V_ALTURA + folga * 2}`}
      className={className}
    >
      <path d={V_CAMINHO} fill="currentColor" fillOpacity={0.1} />
      <path
        d={V_CAMINHO}
        pathLength={100}
        fill="none"
        stroke="currentColor"
        strokeWidth={30}
        strokeLinejoin="round"
        strokeLinecap="round"
        className="rastro-v"
      />
    </svg>
  );
}

/** A logo completa (arara, aro e V): só para o ícone e para a tela de escolher a conta. */
export function LogoCompleta({ className = "" }: { className?: string }) {
  return <span role="img" aria-label="Vestiarium" className={`logo-completa ${className}`} />;
}
