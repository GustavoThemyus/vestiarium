"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { CalendarIcon, HangerIcon, LayersIcon, MenuIcon } from "./icons";
import { useT } from "@/lib/i18n";

const TABS = [
  { href: "/pieces", label: "Peças", Icon: HangerIcon },
  { href: "/build", label: "Montar", Icon: LayersIcon },
  { href: "/schedule", label: "Agenda", Icon: CalendarIcon },
  { href: "/more", label: "Mais", Icon: MenuIcon },
];

export function BottomBar() {
  const t = useT();
  const path = usePathname();
  // The catalog and occasion screens belong to the "More" tab.
  const activeTab = ["/catalogs", "/occasions", "/stats", "/preferences", "/appearance"].some((p) => path.startsWith(p))
    ? "/more"
    : path.startsWith("/looks")
      ? "/build"
      : path;
  const isTabActive = (href: string) => activeTab === href || activeTab.startsWith(href + "/");
  const position = TABS.findIndex(({ href }) => isTabActive(href));
  return (
    <nav
      aria-label={t("Navegação principal")}
      className="fixed inset-x-3 bottom-[calc(env(safe-area-inset-bottom)+0.5rem)] z-30 mx-auto max-w-md rounded-full border border-ink/10 bg-card shadow-[0_4px_16px_rgb(0_0_0/0.08)]"
    >
      <ul className="relative flex p-1.5">
        {/* there is a single highlight and it slides to the chosen tab */}
        {position >= 0 && (
          <li
            aria-hidden
            className="absolute inset-y-1.5 left-1.5 w-[calc((100%-0.75rem)/4)] rounded-full bg-ink/[0.05] transition-transform duration-300 ease-[cubic-bezier(0.3,1.2,0.4,1)] motion-reduce:transition-none dark:bg-ink/10"
            style={{ transform: `translateX(${position * 100}%)` }}
          />
        )}
        {TABS.map(({ href, label, Icon }) => {
          const isCurrent = isTabActive(href);
          return (
            <li key={href} className="relative flex-1">
              <Link
                href={href}
                aria-current={isCurrent ? "page" : undefined}
                className={`flex h-14 flex-col items-center justify-center gap-1 rounded-full text-[11px] transition-colors ${
                  isCurrent ? "font-semibold text-ink" : "text-ink/55"
                }`}
              >
                <Icon width={24} height={24} strokeWidth={isCurrent ? 2.2 : 1.6} />
                {t(label)}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
