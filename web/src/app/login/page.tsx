"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { api, setToken } from "@/lib/api";
import { useToken } from "@/lib/auth";
import { temContas } from "@/lib/contas";
import { BotaoGoogle } from "@/components/google-login";
import { MarcaV } from "@/components/marca";
import { Botao, Campo, CLASSE_INPUT, Erro, mensagemDeErro } from "@/components/ui";

const esquema = z.object({
  nome: z.string().optional(),
  email: z.email("E-mail inválido"),
  senha: z.string().min(8, "A senha precisa ter ao menos 8 caracteres"),
});
type Dados = z.infer<typeof esquema>;

export default function Login() {
  const router = useRouter();
  const token = useToken();
  const [criando, setCriando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors },
  } = useForm<Dados>({ resolver: zodResolver(esquema) });

  useEffect(() => {
    if (token) router.replace("/pecas");
  }, [token, router]);

  // vindo da tela de contas (conta sem sessao): o e-mail ja vem preenchido
  useEffect(() => {
    const email = new URLSearchParams(window.location.search).get("email");
    if (email) setValue("email", email);
  }, [setValue]);

  async function enviar(dados: Dados) {
    setErro(null);
    if (criando && !dados.nome?.trim()) {
      setErro("Informe o nome");
      return;
    }
    setEnviando(true);
    try {
      const r = await api<{ token: string }>(criando ? "/auth/registrar" : "/auth/login", {
        metodo: "POST",
        semToken: true,
        corpo: criando
          ? { nome: dados.nome, email: dados.email, senha: dados.senha }
          : { email: dados.email, senha: dados.senha },
      });
      setToken(r.token);
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  async function entrarComGoogle(credential: string) {
    setErro(null);
    try {
      const r = await api<{ token: string }>("/auth/google", { metodo: "POST", semToken: true, corpo: { credential } });
      setToken(r.token);
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col justify-between gap-8 px-6 pb-[calc(1.5rem+env(safe-area-inset-bottom))] pt-[calc(4rem+env(safe-area-inset-top))]">
      <div className="text-center">
        <MarcaV className="mx-auto h-20 w-auto text-vinho" />
        <p className="mt-4 text-xs uppercase tracking-[0.3em] text-vinho">Vestiarium</p>
        <h1 className="titulo-serif mt-5 text-[2.5rem]">
          {criando ? "Crie seu armário digital" : "Seu guarda-roupa, organizado"}
        </h1>
        <p className="mx-auto mt-3 max-w-xs text-sm leading-relaxed text-tinta/60">
          Suas peças, suas ocasiões e o que combina com o seu gosto, em um lugar só.
        </p>
      </div>

      <form onSubmit={handleSubmit(enviar)} className="flex flex-col gap-4" noValidate>
        {criando && (
          <Campo rotulo="Nome">
            <input {...register("nome")} autoComplete="name" className={CLASSE_INPUT} />
          </Campo>
        )}
        <Campo rotulo="E-mail" erro={errors.email?.message}>
          <input
            {...register("email")}
            type="email"
            inputMode="email"
            autoComplete="email"
            autoCapitalize="none"
            className={CLASSE_INPUT}
          />
        </Campo>
        <Campo rotulo="Senha" erro={errors.senha?.message}>
          <input
            {...register("senha")}
            type="password"
            autoComplete={criando ? "new-password" : "current-password"}
            className={CLASSE_INPUT}
          />
        </Campo>
        {erro && <Erro mensagem={erro} />}
        <Botao type="submit" disabled={enviando} className="mt-2">
          {enviando ? "Aguarde…" : criando ? "Criar conta" : "Entrar"}
        </Botao>
        <BotaoGoogle aoReceber={entrarComGoogle} />
        <Botao variante="fantasma" tamanho="pequeno" onClick={() => setCriando((v) => !v)}>
          {criando ? "Já tenho conta" : "Ainda não tenho conta"}
        </Botao>
        {temContas() && (
          <Botao variante="fantasma" tamanho="pequeno" onClick={() => router.push("/contas")}>
            Escolher uma conta deste aparelho
          </Botao>
        )}
      </form>
    </main>
  );
}
