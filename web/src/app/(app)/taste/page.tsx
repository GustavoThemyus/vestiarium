"use client";

import { LoaderCircle, Send, Sparkles, Trash2 } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { Button, ScreenHeader, CARD_CLASS, INPUT_CLASS, Loading, ErrorBanner, EmptyState, errorMessage } from "@/components/ui";
import { useAssistantActive, useForgetTaste, useTaste, useTasteChat, type ChatMessage } from "@/lib/assistant";
import { useT } from "@/lib/i18n";

const MAX_NOTES = 30;

export default function TastePage() {
  const t = useT();
  const active = useAssistantActive();
  const taste = useTaste();
  const chat = useTasteChat();
  const forget = useForgetTaste();
  const [messages, setMessages] = useState<ChatMessage[]>(() => [
    { role: "ai", text: t("Oi! Vou te fazer algumas perguntas sobre o seu jeito de se vestir, para as dicas e sugestões ficarem mais a sua cara. Para começar: como você descreveria o seu estilo?") },
  ]);
  const [text, setText] = useState("");
  const [error, setError] = useState<string | null>(null);
  const end = useRef<HTMLDivElement>(null);

  useEffect(() => {
    end.current?.scrollIntoView({ block: "nearest", behavior: "smooth" });
  }, [messages, chat.isPending]);

  async function send(e: React.FormEvent) {
    e.preventDefault();
    const message = text.trim();
    if (!message || chat.isPending) return;
    const next: ChatMessage[] = [...messages, { role: "user", text: message }];
    setMessages(next);
    setText("");
    setError(null);
    try {
      const r = await chat.mutateAsync(next);
      setMessages([...next, { role: "ai", text: r.reply }]);
    } catch (err) {
      setError(errorMessage(err));
      setText(message);
      setMessages(messages);
    }
  }

  const notes = taste.data?.notes ?? [];

  return (
    <>
      <ScreenHeader title={t("Treinar a IA")} backHref="/more" />
      <div className="flex flex-col gap-3 px-5 pb-4 pt-1">
        <p className="px-1 text-xs leading-relaxed text-ink/60">
          {t("Converse com a IA para ela conhecer o seu gosto. Ela passa a usar isso na dica do look, na escolha do dia e na ordem das sugestões. As combinações de cores e as regras de dress code e clima continuam sendo calculadas pelo próprio app.")}
        </p>

        {!active ? (
          <EmptyState title={t("IA desligada")} text={t("O servidor não está com a IA ativa agora.")} />
        ) : (
          <>
            <section aria-label={t("Conversa")} className={`${CARD_CLASS} flex flex-col gap-3 p-4`} aria-live="polite">
              {messages.map((m, i) => (
                <p
                  key={i}
                  className={`max-w-[85%] whitespace-pre-wrap rounded-3xl px-4 py-3 text-[15px] leading-snug ${
                    m.role === "user" ? "self-end bg-wine text-on-wine" : "self-start bg-cream"
                  }`}
                >
                  {m.text}
                </p>
              ))}
              {chat.isPending && (
                <p role="status" className="flex items-center gap-2 self-start rounded-3xl bg-cream px-4 py-3 text-sm text-ink/60">
                  <LoaderCircle size={16} className="animate-spin" />
                  {t("Pensando…")}
                </p>
              )}
              <div ref={end} />
            </section>
            {error && <ErrorBanner message={error} />}
            <p className="px-1 text-xs text-ink/55">{t("Usa o Gemini na cota gratuita: o Google pode usar o que é enviado para melhorar os produtos dele.")}</p>

            <section aria-label={t("O que a IA já sabe")} className={`${CARD_CLASS} flex flex-col gap-3 p-5`}>
              <div className="flex items-center justify-between gap-3">
                <h2 className="flex items-center gap-2 text-base font-medium">
                  <Sparkles size={18} aria-hidden />
                  {t("O que a IA já sabe")}
                </h2>
                <span className="text-xs text-ink/55">{notes.length}/{MAX_NOTES}</span>
              </div>
              {taste.isPending ? (
                <Loading type="rows" />
              ) : taste.isError ? (
                <ErrorBanner message={errorMessage(taste.error)} />
              ) : notes.length === 0 ? (
                <p className="text-sm text-ink/55">{t("Nada ainda. Conforme você conversa, a IA anota aqui o que aprendeu.")}</p>
              ) : (
                <>
                  <ul className="flex flex-col gap-2">
                    {notes.map((n) => (
                      <li key={n.id} className="flex items-center gap-3">
                        <span className="min-w-0 flex-1 text-sm leading-snug">{n.text}</span>
                        <button
                          type="button"
                          aria-label={t("Esquecer: {0}", n.text)}
                          disabled={forget.isPending}
                          onClick={() => forget.mutate(n.id)}
                          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-cream text-ink/60"
                        >
                          <Trash2 size={18} />
                        </button>
                      </li>
                    ))}
                  </ul>
                  <Button variant="danger" size="small" disabled={forget.isPending} onClick={() => forget.mutate(null)}>
                    <Trash2 />
                    {t("Esquecer tudo")}
                  </Button>
                </>
              )}
              {forget.isError && <ErrorBanner message={errorMessage(forget.error)} />}
            </section>
          </>
        )}
      </div>

      {active && (
        <form
          onSubmit={send}
          className="fade-above sticky bottom-(--bar) z-10 mt-auto after:absolute after:inset-x-0 after:top-full after:h-(--bar) after:bg-cream flex gap-2 bg-cream px-5 pb-3 pt-3"
        >
          <input
            value={text}
            onChange={(e) => setText(e.target.value)}
            maxLength={600}
            aria-label={t("Sua mensagem")}
            placeholder={t("Escreva aqui…")}
            className={INPUT_CLASS}
          />
          <Button type="submit" aria-label={t("Enviar")} disabled={!text.trim() || chat.isPending} className="!px-0 w-14 shrink-0">
            <Send />
          </Button>
        </form>
      )}
    </>
  );
}
