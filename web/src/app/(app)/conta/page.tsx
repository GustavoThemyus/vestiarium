"use client";

import { useRouter } from "next/navigation";
import { useQueryClient } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { Avatar } from "@/components/avatar";
import { EditorDeFoto } from "@/components/editor-foto";
import { IconeCamera, IconeSair } from "@/components/icones";
import { Botao, CabecalhoTela, CLASSE_CARTAO, CLASSE_INPUT, Campo, Carregando, Erro, mensagemDeErro } from "@/components/ui";
import { setToken } from "@/lib/api";
import { sairDaConta } from "@/lib/contas";
import { useConta, useFotoDaConta, useRenomearConta, useTrocarSenha } from "@/lib/queries";

export default function Conta() {
  const conta = useConta();
  const router = useRouter();
  const qc = useQueryClient();

  function sair() {
    if (conta.data) sairDaConta(conta.data.id);
    qc.clear();
    setToken(null);
    router.replace("/contas");
  }

  return (
    <>
      <CabecalhoTela titulo="Conta" voltar="/mais" />
      <div className="flex flex-col gap-6 px-5 py-2">
        {conta.isPending ? (
          <Carregando />
        ) : conta.isError ? (
          <Erro mensagem={mensagemDeErro(conta.error)} />
        ) : (
          <>
            <Foto nome={conta.data.nome} fotoUrl={conta.data.fotoUrl} />
            <Nome nomeAtual={conta.data.nome} email={conta.data.email} />
            <Senha temSenha={conta.data.temSenha} google={conta.data.google} />
            <section className="flex flex-col gap-3">
              <Botao variante="secundario" onClick={() => router.push("/contas")}>
                Trocar de conta
              </Botao>
              <Botao variante="perigo" onClick={sair}>
                <IconeSair width={20} height={20} />
                Sair desta conta
              </Botao>
            </section>
          </>
        )}
      </div>
    </>
  );
}

function Foto({ nome, fotoUrl }: { nome: string; fotoUrl: string | null }) {
  const entrada = useRef<HTMLInputElement>(null);
  const [arquivo, setArquivo] = useState<File | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const foto = useFotoDaConta();

  async function remover() {
    setErro(null);
    try {
      await foto.mutateAsync(null);
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  return (
    <section className={`${CLASSE_CARTAO} flex flex-col items-center gap-4 px-5 py-6`}>
      <Avatar nome={nome} fotoUrl={fotoUrl} className="h-28 w-28 text-4xl" />
      <div className="flex w-full gap-3">
        <Botao variante="secundario" tamanho="pequeno" className="flex-1" onClick={() => entrada.current?.click()}>
          <IconeCamera width={18} height={18} />
          {fotoUrl ? "Trocar foto" : "Adicionar foto"}
        </Botao>
        {fotoUrl && (
          <Botao variante="perigo" tamanho="pequeno" onClick={remover} disabled={foto.isPending}>
            Remover
          </Botao>
        )}
      </div>
      {erro && <Erro mensagem={erro} />}
      <input
        ref={entrada}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          setArquivo(e.target.files?.[0] ?? null);
          e.target.value = ""; // permite escolher a mesma foto de novo
        }}
      />
      <EditorDeFoto
        arquivo={arquivo}
        aoCancelar={() => setArquivo(null)}
        aoSalvar={async (blob) => {
          await foto.mutateAsync(blob);
          setArquivo(null);
        }}
      />
    </section>
  );
}

function Nome({ nomeAtual, email }: { nomeAtual: string; email: string }) {
  const renomear = useRenomearConta();
  const [nome, setNome] = useState(nomeAtual);
  const [erro, setErro] = useState<string | null>(null);
  const [salvo, setSalvo] = useState(false);

  async function salvar(e: React.FormEvent) {
    e.preventDefault();
    setErro(null);
    setSalvo(false);
    try {
      await renomear.mutateAsync(nome);
      setSalvo(true);
    } catch (err) {
      setErro(mensagemDeErro(err));
    }
  }

  return (
    <form onSubmit={salvar} className={`${CLASSE_CARTAO} flex flex-col gap-4 px-5 py-5`}>
      <Campo rotulo="Nome">
        <input value={nome} onChange={(e) => setNome(e.target.value)} autoComplete="name" className={CLASSE_INPUT} />
      </Campo>
      <Campo rotulo="E-mail">
        <input value={email} readOnly className={`${CLASSE_INPUT} opacity-60`} />
      </Campo>
      {erro && <Erro mensagem={erro} />}
      {salvo && <p className="text-sm text-tinta/60">Nome salvo.</p>}
      <Botao type="submit" disabled={renomear.isPending || !nome.trim() || nome.trim() === nomeAtual}>
        {renomear.isPending ? "Salvando…" : "Salvar nome"}
      </Botao>
    </form>
  );
}

function Senha({ temSenha, google }: { temSenha: boolean; google: boolean }) {
  const trocar = useTrocarSenha();
  const [atual, setAtual] = useState("");
  const [nova, setNova] = useState("");
  const [erro, setErro] = useState<string | null>(null);
  const [feito, setFeito] = useState(false);

  async function salvar(e: React.FormEvent) {
    e.preventDefault();
    setErro(null);
    setFeito(false);
    try {
      await trocar.mutateAsync({ senhaAtual: temSenha ? atual : undefined, novaSenha: nova });
      setAtual("");
      setNova("");
      setFeito(true);
    } catch (err) {
      setErro(mensagemDeErro(err));
    }
  }

  return (
    <form onSubmit={salvar} className={`${CLASSE_CARTAO} flex flex-col gap-4 px-5 py-5`}>
      <h2 className="titulo-serif text-xl">{temSenha ? "Trocar senha" : "Definir senha"}</h2>
      {google && (
        <p className="text-sm leading-relaxed text-tinta/60">
          {temSenha
            ? "Esta conta também entra com o Google."
            : "Você entrou com o Google e ainda não tem senha. Defina uma se quiser entrar também com e-mail e senha."}
        </p>
      )}
      {temSenha && (
        <Campo rotulo="Senha atual">
          <input type="password" value={atual} onChange={(e) => setAtual(e.target.value)} autoComplete="current-password" className={CLASSE_INPUT} />
        </Campo>
      )}
      <Campo rotulo="Nova senha (mínimo 8 caracteres)">
        <input type="password" value={nova} onChange={(e) => setNova(e.target.value)} autoComplete="new-password" className={CLASSE_INPUT} />
      </Campo>
      {erro && <Erro mensagem={erro} />}
      {feito && <p className="text-sm text-tinta/60">Senha salva.</p>}
      <Botao type="submit" variante="secundario" disabled={trocar.isPending || (temSenha && !atual) || nova.length < 8}>
        {trocar.isPending ? "Salvando…" : temSenha ? "Trocar senha" : "Definir senha"}
      </Botao>
    </form>
  );
}
