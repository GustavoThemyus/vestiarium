"use client";

import { Check, KeyRound, Trash2, Users } from "lucide-react";
import { useRouter } from "next/navigation";
import { useQueryClient } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { Avatar } from "@/components/avatar";
import { PhotoEditor } from "@/components/photo-editor";
import { CameraIcon, LogoutIcon } from "@/components/icons";
import { Button, ScreenHeader, CARD_CLASS, INPUT_CLASS, Field, Loading, ErrorBanner, errorMessage } from "@/components/ui";
import { setToken } from "@/lib/api";
import { signOut } from "@/lib/accounts";
import { useAccount, useAccountPhoto, useRenameAccount, useChangePassword } from "@/lib/queries";
import { useT } from "@/lib/i18n";

export default function Account() {
  const t = useT();
  const account = useAccount();
  const router = useRouter();
  const qc = useQueryClient();

  function leave() {
    if (account.data) signOut(account.data.id);
    qc.clear();
    setToken(null);
    router.replace("/accounts");
  }

  return (
    <>
      <ScreenHeader title={t("Conta")} backHref="/more" />
      <div className="flex flex-col gap-6 px-5 py-2">
        {account.isPending ? (
          <Loading />
        ) : account.isError ? (
          <ErrorBanner message={errorMessage(account.error)} />
        ) : (
          <>
            <Photo name={account.data.name} photoUrl={account.data.photoUrl} />
            <NameField currentName={account.data.name} email={account.data.email} />
            <PasswordSection hasPassword={account.data.hasPassword} google={account.data.google} />
            <section className="flex flex-col gap-3">
              <Button variant="secondary" onClick={() => router.push("/accounts")}>
                <Users />
                {t("Trocar de conta")}
              </Button>
              <Button variant="danger" onClick={leave}>
                <LogoutIcon width={20} height={20} />
                {t("Sair desta conta")}
              </Button>
            </section>
          </>
        )}
      </div>
    </>
  );
}

function Photo({ name, photoUrl }: { name: string; photoUrl: string | null }) {
  const t = useT();
  const entry = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [error, setError] = useState<string | null>(null);
  const photo = useAccountPhoto();

  async function removeItem() {
    setError(null);
    try {
      await photo.mutateAsync(null);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <section className={`${CARD_CLASS} flex flex-col items-center gap-4 px-5 py-6`}>
      <Avatar name={name} photoUrl={photoUrl} className="h-28 w-28 text-4xl" />
      <div className="flex w-full gap-3">
        <Button variant="secondary" size="small" className="flex-1" onClick={() => entry.current?.click()}>
          <CameraIcon width={18} height={18} />
          {photoUrl ? t("Trocar foto") : t("Adicionar foto")}
        </Button>
        {photoUrl && (
          <Button variant="danger" size="small" onClick={removeItem} disabled={photo.isPending}>
            <Trash2 />
            {t("Remover")}
          </Button>
        )}
      </div>
      {error && <ErrorBanner message={error} />}
      <input
        ref={entry}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          setFile(e.target.files?.[0] ?? null);
          e.target.value = ""; // allows picking the same photo again
        }}
      />
      <PhotoEditor
        file={file}
        onCancel={() => setFile(null)}
        onSave={async (blob) => {
          await photo.mutateAsync(blob);
          setFile(null);
        }}
      />
    </section>
  );
}

function NameField({ currentName, email }: { currentName: string; email: string }) {
  const t = useT();
  const rename = useRenameAccount();
  const [name, setName] = useState(currentName);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);

  async function save(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setSaved(false);
    try {
      await rename.mutateAsync(name);
      setSaved(true);
    } catch (err) {
      setError(errorMessage(err));
    }
  }

  return (
    <form onSubmit={save} className={`${CARD_CLASS} flex flex-col gap-4 px-5 py-5`}>
      <Field label={t("Nome")}>
        <input value={name} onChange={(e) => setName(e.target.value)} autoComplete="name" className={INPUT_CLASS} />
      </Field>
      <Field label={t("E-mail")}>
        <input value={email} readOnly className={`${INPUT_CLASS} opacity-60`} />
      </Field>
      {error && <ErrorBanner message={error} />}
      {saved && <p className="text-sm text-ink/60">{t("Nome salvo.")}</p>}
      <Button type="submit" disabled={rename.isPending || !name.trim() || name.trim() === currentName}>
        <Check />
        {rename.isPending ? t("Salvando…") : t("Salvar nome")}
      </Button>
    </form>
  );
}

function PasswordSection({ hasPassword, google }: { hasPassword: boolean; google: boolean }) {
  const t = useT();
  const swap = useChangePassword();
  const [current, setCurrent] = useState("");
  const [newOne, setNew] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState(false);

  async function save(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setDone(false);
    try {
      await swap.mutateAsync({ currentPassword: hasPassword ? current : undefined, newPassword: newOne });
      setCurrent("");
      setNew("");
      setDone(true);
    } catch (err) {
      setError(errorMessage(err));
    }
  }

  return (
    <form onSubmit={save} className={`${CARD_CLASS} flex flex-col gap-4 px-5 py-5`}>
      <h2 className="title-serif text-xl">{hasPassword ? t("Trocar senha") : t("Definir senha")}</h2>
      {google && (
        <p className="text-sm leading-relaxed text-ink/60">
          {hasPassword
            ? t("Esta conta também entra com o Google.")
            : t("Você entrou com o Google e ainda não tem senha. Defina uma se quiser entrar também com e-mail e senha.")}
        </p>
      )}
      {hasPassword && (
        <Field label={t("Senha atual")}>
          <input type="password" value={current} onChange={(e) => setCurrent(e.target.value)} autoComplete="current-password" className={INPUT_CLASS} />
        </Field>
      )}
      <Field label={t("Nova senha (mínimo 8 caracteres)")}>
        <input type="password" value={newOne} onChange={(e) => setNew(e.target.value)} autoComplete="new-password" className={INPUT_CLASS} />
      </Field>
      {error && <ErrorBanner message={error} />}
      {done && <p className="text-sm text-ink/60">{t("Senha salva.")}</p>}
      <Button type="submit" variant="secondary" disabled={swap.isPending || (hasPassword && !current) || newOne.length < 8}>
        <KeyRound />
        {swap.isPending ? t("Salvando…") : hasPassword ? t("Trocar senha") : t("Definir senha")}
      </Button>
    </form>
  );
}
