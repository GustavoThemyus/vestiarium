"use client";

import { LoaderCircle, LogIn, UserPlus, Users } from "lucide-react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { api, setToken } from "@/lib/api";
import { useToken } from "@/lib/auth";
import { hasAccounts } from "@/lib/accounts";
import { GoogleButton } from "@/components/google-login";
import { LogoV } from "@/components/logo";
import { Button, Field, INPUT_CLASS, ErrorBanner, errorMessage } from "@/components/ui";
import { useT } from "@/lib/i18n";
import { LangSwitch } from "@/components/lang-switch";

const schema = z.object({
  name: z.string().optional(),
  email: z.email("E-mail inválido"),
  password: z.string().min(8, "A senha precisa ter ao menos 8 caracteres"),
});
type Details = z.infer<typeof schema>;

export default function Login() {
  const t = useT();
  const router = useRouter();
  const token = useToken();
  const [creating, setCreating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors },
  } = useForm<Details>({ resolver: zodResolver(schema) });

  useEffect(() => {
    if (token) router.replace("/pieces");
  }, [token, router]);

  // coming from the accounts screen (account without a session): the e-mail is already filled in
  useEffect(() => {
    const email = new URLSearchParams(window.location.search).get("email");
    if (email) setValue("email", email);
  }, [setValue]);

  async function upload(values: Details) {
    setError(null);
    if (creating && !values.name?.trim()) {
      setError(t("Informe o nome"));
      return;
    }
    setSubmitting(true);
    try {
      const r = await api<{ token: string }>(creating ? "/auth/register" : "/auth/login", {
        method: "POST",
        withoutToken: true,
        body: creating
          ? { name: values.name, email: values.email, password: values.password }
          : { email: values.email, password: values.password },
      });
      setToken(r.token);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSubmitting(false);
    }
  }

  async function signInWithGoogle(credential: string) {
    setError(null);
    try {
      const r = await api<{ token: string }>("/auth/google", { method: "POST", withoutToken: true, body: { credential } });
      setToken(r.token);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <main className="relative mx-auto flex w-full max-w-md flex-1 flex-col justify-between gap-8 px-6 pb-[calc(1.5rem+env(safe-area-inset-bottom))] pt-[calc(4rem+env(safe-area-inset-top))]">
      <LangSwitch className="absolute right-4 top-[calc(0.75rem+env(safe-area-inset-top))]" />
      <div className="text-center">
        <LogoV className="mx-auto h-20 w-auto text-wine" />
        <p className="mt-4 text-xs uppercase tracking-[0.3em] text-wine">Vestiarium</p>
        <h1 className="title-serif mt-5 text-[2.5rem]">
          {creating ? t("Crie seu armário digital") : t("Seu guarda-roupa, organizado")}
        </h1>
        <p className="mx-auto mt-3 max-w-xs text-sm leading-relaxed text-ink/60">
          {t("Suas peças, suas ocasiões e o que combina com o seu gosto, em um lugar só.")}
        </p>
      </div>

      <form onSubmit={handleSubmit(upload)} className="flex flex-col gap-4" noValidate>
        {creating && (
          <Field label={t("Nome")}>
            <input {...register("name")} autoComplete="name" className={INPUT_CLASS} />
          </Field>
        )}
        <Field label={t("E-mail")} error={errors.email?.message && t(errors.email.message)}>
          <input
            {...register("email")}
            type="email"
            inputMode="email"
            autoComplete="email"
            autoCapitalize="none"
            className={INPUT_CLASS}
          />
        </Field>
        <Field label={t("Senha")} error={errors.password?.message && t(errors.password.message)}>
          <input
            {...register("password")}
            type="password"
            autoComplete={creating ? "new-password" : "current-password"}
            className={INPUT_CLASS}
          />
        </Field>
        {error && <ErrorBanner message={error} />}
        <Button type="submit" disabled={submitting} className="mt-2">
          {submitting ? <LoaderCircle className="animate-spin" /> : creating ? <UserPlus /> : <LogIn />}
          {submitting ? t("Aguarde…") : creating ? t("Criar conta") : t("Entrar")}
        </Button>
        <GoogleButton onReceive={signInWithGoogle} />
        <Button variant="ghost" size="small" onClick={() => setCreating((v) => !v)}>
          {creating ? <LogIn /> : <UserPlus />}
          {creating ? t("Já tenho conta") : t("Ainda não tenho conta")}
        </Button>
        {hasAccounts() && (
          <Button variant="ghost" size="small" onClick={() => router.push("/accounts")}>
            <Users />
            {t("Escolher uma conta deste aparelho")}
          </Button>
        )}
      </form>
    </main>
  );
}
