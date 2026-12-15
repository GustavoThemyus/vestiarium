"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { useToken } from "@/lib/auth";
import { BarraInferior } from "@/components/barra-inferior";
import { Carregando } from "@/components/ui";

export default function LayoutApp({ children }: { children: React.ReactNode }) {
  const token = useToken();
  const router = useRouter();

  useEffect(() => {
    if (token === null) router.replace("/login");
  }, [token, router]);

  if (!token) return <Carregando />;

  return (
    <>
      <div className="mx-auto flex w-full max-w-xl flex-1 flex-col pb-[calc(4.5rem+env(safe-area-inset-bottom))]">
        {children}
      </div>
      <BarraInferior />
    </>
  );
}
