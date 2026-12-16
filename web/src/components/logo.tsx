import { V_HEIGHT, V_PATH, V_WIDTH } from "./logo-data";

/**
 * The brand V, without the ring: contour closed on top and gap open inside. Painted with the text color (follows
 * the theme).
 */
export function LogoV({ className = "" }: { className?: string }) {
  return (
    <svg role="img" aria-label="Vestiarium" viewBox={`0 0 ${V_WIDTH} ${V_HEIGHT}`} fill="currentColor" className={className}>
      <path d={V_PATH} fillRule="evenodd" />
    </svg>
  );
}
