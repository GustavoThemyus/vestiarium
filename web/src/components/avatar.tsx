/* eslint-disable @next/next/no-img-element */
/** Foto de perfil redonda; sem foto, as iniciais sobre o vinho. */
export function Avatar({ nome, fotoUrl, className = "h-12 w-12 text-lg" }: { nome: string; fotoUrl?: string | null; className?: string }) {
  const iniciais = nome
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() ?? "")
    .join("");
  return fotoUrl ? (
    <img src={fotoUrl} alt="" className={`shrink-0 rounded-full bg-linha object-cover ${className}`} />
  ) : (
    <span
      aria-hidden
      className={`flex shrink-0 items-center justify-center rounded-full bg-vinho font-medium text-sobre-vinho ${className}`}
    >
      {iniciais || "?"}
    </span>
  );
}
