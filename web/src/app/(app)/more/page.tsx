"use client";

import { Bookmark, CalendarHeart, ChartColumn, Droplet, Flower2, type LucideIcon, Palette, Ruler, Scissors, Shirt, Sparkles, SunMoon, UserRound } from "lucide-react";
import Link from "next/link";
import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { setToken } from "@/lib/api";
import { signOut } from "@/lib/accounts";
import { useAccount } from "@/lib/queries";
import { Avatar } from "@/components/avatar";
import { Button, ScreenHeader, CARD_CLASS } from "@/components/ui";
import { LogoutIcon, ArrowIcon } from "@/components/icons";
import { useT } from "@/lib/i18n";
import { useAssistantActive } from "@/lib/assistant";

const USO = [
  { href: "/looks", label: "Meus looks", icon: Bookmark, help: "Looks salvos e favoritos" },
  { href: "/stats", label: "Uso das peças", icon: ChartColumn, help: "Mais usadas, último uso e nunca usadas" },
  { href: "/preferences", label: "Seu gosto de cores", icon: Palette, help: "O que combina, o que não, e o que o app aprendeu" },
  { href: "/taste", label: "Treinar a IA", icon: Sparkles, help: "Converse para a IA conhecer o seu gosto de roupa", ai: true },
];

const CONFIGURACAO = [
  { href: "/account", label: "Conta", icon: UserRound, help: "Foto de perfil, nome, senha e trocar de conta" },
  { href: "/appearance", label: "Aparência", icon: SunMoon, help: "Modo escuro, idioma e ícone do app" },
];

const ITEMS = [
  { href: "/catalogs/categories", label: "Categorias", icon: Shirt, help: "Blusa, calça, blazer…" },
  { href: "/catalogs/colors", label: "Cores", icon: Droplet, help: "Sua paleta, com hexadecimal" },
  { href: "/catalogs/patterns", label: "Estampas", icon: Flower2, help: "Listrada, xadrez, floral…" },
  { href: "/catalogs/fabrics", label: "Tecidos", icon: Scissors, help: "Algodão, linho, malha…" },
  { href: "/catalogs/sleeve-lengths", label: "Comprimentos de manga", icon: Ruler, help: "Do mais curto ao mais longo" },
  { href: "/occasions", label: "Ocasiões", icon: CalendarHeart, help: "Dress code de cada ocasião" },
];

export default function MorePage() {
  const t = useT();
  const router = useRouter();
  const qc = useQueryClient();

  const account = useAccount();
  const aiActive = useAssistantActive();

  function leave() {
    if (account.data) signOut(account.data.id);
    qc.clear();
    setToken(null);
    router.replace("/accounts");
  }

  return (
    <>
      <ScreenHeader title={t("Mais")} />
      <div className="flex flex-col gap-6 px-5 py-2">
        <Link href="/account" className={`${CARD_CLASS} flex items-center gap-4 px-5 py-4 active:bg-cream`}>
          <Avatar name={account.data?.name ?? ""} photoUrl={account.data?.photoUrl} className="h-14 w-14 text-xl" />
          <span className="min-w-0 flex-1">
            <span className="block truncate text-lg">{account.data?.name ?? t("Sua conta")}</span>
            <span className="block truncate text-xs text-ink/55">{account.data?.email ?? t("Configurações da conta")}</span>
          </span>
          <ArrowIcon width={20} height={20} className="shrink-0 text-ink/35" />
        </Link>
        <ListPage title={t("Configuração")} items={CONFIGURACAO} />
        <ListPage title={t("Looks e uso")} items={USO.filter((i) => !i.ai || aiActive)} />
        <ListPage title={t("Suas listas, você cria e edita")} items={ITEMS} />
        <Button variant="secondary" onClick={leave}>
          <LogoutIcon width={20} height={20} />
          {t("Sair")}
        </Button>
      </div>
    </>
  );
}

function ListPage({ title, items }: { title: string; items: { href: string; label: string; help: string; icon: LucideIcon; ai?: boolean }[] }) {
  const t = useT();
  return (
        <section>
          <h2 className="mb-2 px-1 text-sm text-ink/55">{title}</h2>
          <ul className={`${CARD_CLASS} overflow-hidden`}>
            {items.map((i) => (
              <li key={i.href} className="border-b border-line/70 last:border-0">
                <Link href={i.href} className="flex min-h-[4.25rem] items-center gap-3 px-5 py-3 active:bg-cream">
                  <span aria-hidden className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-cream text-wine">
                    <i.icon size={20} />
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block text-base">{t(i.label)}</span>
                    <span className="block truncate text-xs text-ink/55">{t(i.help)}</span>
                  </span>
                  <ArrowIcon width={20} height={20} className="shrink-0 text-ink/35" />
                </Link>
              </li>
            ))}
          </ul>
        </section>
  );
}
