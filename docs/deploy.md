# Deploy do Vestiarium

Tudo em plano gratuito, sem cartão:

| Peça | Serviço | Observação |
|---|---|---|
| Banco Postgres (inclui as fotos) | Neon | região AWS US East; suspende após 5 min ocioso e acorda em ~1 s |
| API Spring Boot (Docker) | Render | região Virginia; hiberna após 15 min parada |
| Front PWA Next.js | Vercel | pasta `web/` |

As fotos ficam na tabela `peca_foto` do próprio Postgres (JPEG de até 300 KB, já comprimido no celular), e a API
serve em `/fotos/{id}` com cache de 1 ano no navegador. 300 peças ocupam cerca de 90 MB dos 512 MB do Neon.
Se um dia precisar de mais espaço, definir `SUPABASE_URL` e `SUPABASE_SERVICE_KEY` troca para o Supabase Storage
sem mudar o app (fotos já existentes continuam no banco).

## 1. Neon (banco)

1. Crie a conta em https://neon.tech (entra com GitHub ou e-mail) e um projeto `vestiarium`, região **AWS US East 1**.
2. Na tela do projeto, botão **Connect**. **Desligue** a chave "Connection pooling" (o Flyway precisa de conexão direta).
3. Copie host, banco, usuário e senha da string que aparece e monte:
   - `DB_URL=jdbc:postgresql://<host>/<banco>?sslmode=require`
   - `DB_USER=<usuário>`
   - `DB_PASSWORD=<senha>`

As tabelas são criadas sozinhas pelo Flyway no primeiro start da API.

## 2. GitHub

O Render lê o código de um repositório. Crie um repositório **privado** vazio e, na pasta do projeto:

```bash
git init && git add . && git commit -m "Vestiarium" && git branch -M main
git remote add origin git@github.com:<usuario>/vestiarium.git && git push -u origin main
```

O `.gitignore` já deixa de fora `target/`, `web/node_modules/`, `web/.next/` e `.env`.

## 3. Render (API)

1. https://dashboard.render.com → **New → Blueprint** → escolha o repositório. Ele lê o `render.yaml`.
2. Preencha `DB_URL`, `DB_USER` e `DB_PASSWORD` (do passo 1). `JWT_SECRET` é gerado sozinho.
3. Deixe `CORS_ORIGENS` e `PUBLIC_URL` em branco por enquanto; preencha depois do passo 4.
4. Quando o deploy terminar, abra `https://<nome>.onrender.com/saude`: deve responder `{"status":"ok"}`.

## 4. Vercel (front)

1. https://vercel.com/new → importe o mesmo repositório, **Root Directory = `web`**.
2. Variável de ambiente: `NEXT_PUBLIC_API_URL=https://<nome>.onrender.com` (sem barra no fim).
3. Deploy. Copie a URL final (`https://<app>.vercel.app`).

## 5. Fechar o ciclo

No Render, preencha `CORS_ORIGENS=https://<app>.vercel.app` e `PUBLIC_URL=https://<nome>.onrender.com`, e salve
(o serviço reinicia). `PUBLIC_URL` é o endereço que vai dentro da URL de cada foto, então defina antes de cadastrar fotos.

Abra o app no celular, crie a conta, cadastre uma peça com foto e use **Adicionar à tela inicial**.

## Observações

- A primeira chamada depois de 15 min parada leva cerca de 30 s (o app mostra o aviso de servidor lento).
  O workflow `.github/workflows/keepalive.yml` chama `/saude` de 10 em 10 min entre 06h e 23h50 (Brasília) e evita isso
  durante o dia. De madrugada a API hiberna de propósito. Se o GitHub pausar o agendamento (60 dias sem commit),
  reative em Actions → Manter API acordada → Enable workflow.
- Para trocar a chave do JWT, mude `JWT_SECRET`: todo mundo precisa entrar de novo.
- Backup: o Neon gratuito guarda 6 horas de histórico. Para um backup seu, `pg_dump` com a string de conexão.
