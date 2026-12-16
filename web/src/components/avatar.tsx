/* eslint-disable @next/next/no-img-element */
/** Round profile photo; without one, the initials over the wine color. */
export function Avatar({ name, photoUrl, className = "h-12 w-12 text-lg" }: { name: string; photoUrl?: string | null; className?: string }) {
  const initials = name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() ?? "")
    .join("");
  return photoUrl ? (
    <img src={photoUrl} alt="" className={`shrink-0 rounded-full bg-line object-cover ${className}`} />
  ) : (
    <span
      aria-hidden
      className={`flex shrink-0 items-center justify-center rounded-full bg-wine font-medium text-on-wine ${className}`}
    >
      {initials || "?"}
    </span>
  );
}
