"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect } from "react";
import { useToken } from "@/lib/auth";
import { AWAY_MS, readAccounts, markActivity, registerAccount, hasAccounts, idleDuration } from "@/lib/accounts";
import { useAccount } from "@/lib/queries";
import { BottomBar } from "@/components/bottom-bar";
import { Loading } from "@/components/ui";

export default function AppLayout({ children }: { children: React.ReactNode }) {
  const token = useToken();
  const router = useRouter();
  const path = usePathname();
  const account = useAccount(Boolean(token));

  useEffect(() => {
    // not logged in: if this device already knows accounts, show the list; otherwise, the login
    if (token === null) router.replace(hasAccounts() ? "/accounts" : "/login");
  }, [token, router]);

  // remembers the account on this device (and its token) for the account picker
  useEffect(() => {
    if (token && account.data) registerAccount(account.data, token);
  }, [token, account.data]);

  // after a while without using the app, coming back shows the account picker
  useEffect(() => {
    if (!token) return;
    function checkIdle() {
      const idleTime = idleDuration();
      if (idleTime !== null && idleTime > AWAY_MS && readAccounts().length > 0) {
        router.replace(`/accounts?back=${encodeURIComponent(path + window.location.search)}`);
      } else {
        markActivity();
      }
    }
    checkIdle();

    let last = Date.now();
    const onActivity = () => {
      if (Date.now() - last > 15_000) {
        last = Date.now();
        markActivity();
      }
    };
    const onVisibilityChange = () => (document.visibilityState === "visible" ? checkIdle() : markActivity());
    document.addEventListener("visibilitychange", onVisibilityChange);
    window.addEventListener("pagehide", markActivity);
    window.addEventListener("pointerdown", onActivity);
    window.addEventListener("keydown", onActivity);
    return () => {
      document.removeEventListener("visibilitychange", onVisibilityChange);
      window.removeEventListener("pagehide", markActivity);
      window.removeEventListener("pointerdown", onActivity);
      window.removeEventListener("keydown", onActivity);
    };
    // depends only on the login: changing screens must not restart the check
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token]);

  if (!token) return <Loading type="screen" />;

  // the four tabs appear rising slightly; internal screens slide in from the side
  const animationClass = ["/pieces", "/build", "/schedule", "/more"].includes(path) ? "tab-enter" : "page-enter";

  return (
    <>
      {/*
         overflow-x-clip: the screen sliding in must not widen the page (and, not creating a scroll box, it keeps
         sticky working)
       */}
      <div className="flex w-full flex-1 flex-col overflow-x-clip">
        <div
          key={path}
          data-screen
          // the animation is only for the arrival: it is removed afterwards, so content loaded later does not repeat the movement
          onAnimationEnd={(e) => {
            if (e.animationName.startsWith("entra-")) e.currentTarget.classList.remove(animationClass);
          }}
          className={`${animationClass} mx-auto flex w-full max-w-xl flex-1 flex-col pb-(--bar)`}>
          {children}
        </div>
      </div>
      <BottomBar />
    </>
  );
}
