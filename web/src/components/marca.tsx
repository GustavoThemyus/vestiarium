/** O V pendurado, identidade do app. Pinta com a cor do texto, então acompanha o tema. */
export function MarcaV({ className = "" }: { className?: string }) {
  return <span role="img" aria-label="Vestiarium" className={`marca-v ${className}`} />;
}
