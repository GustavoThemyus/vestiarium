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
4. Quando o deploy terminar, abra `https://<nome>.onrender.com/health`: deve responder `{"status":"ok"}`.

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
  O workflow `.github/workflows/keepalive.yml` chama `/health` de 10 em 10 min entre 06h e 23h50 (Brasília) e evita isso
  durante o dia. De madrugada a API hiberna de propósito. Se o GitHub pausar o agendamento (60 dias sem commit),
  reative em Actions → Manter API acordada → Enable workflow.
- Para trocar a chave do JWT, mude `JWT_SECRET`: todo mundo precisa entrar de novo.
- Backup: o Neon gratuito guarda 6 horas de histórico. Para um backup seu, `pg_dump` com a string de conexão.

## Login com Google (opcional)

O botão "Continuar com Google" só aparece quando o servidor tem o ID do cliente do Google. Sem ele, o app funciona só com e-mail e senha. O ID do cliente é público (não é senha) e não há segredo para guardar: o servidor confere a assinatura do token com as chaves públicas do Google.

1. Abra <https://console.cloud.google.com/> com a conta Google que será a dona do app e crie um projeto (por exemplo, "Vestiarium").
2. Menu **APIs e serviços → Tela de permissão OAuth** (ou **Google Auth Platform → Branding**). Tipo de usuário: **Externo**. Preencha o nome do app, o e-mail de suporte e o e-mail do desenvolvedor. Em **Publicar app**, mude de "Em teste" para **Em produção**, senão só os e-mails cadastrados como testadores conseguem entrar. Com os escopos padrão (e-mail, perfil e openid) o Google não pede revisão.
3. **APIs e serviços → Credenciais → Criar credenciais → ID do cliente OAuth**. Tipo: **Aplicativo da Web**. Em **Origens JavaScript autorizadas** coloque `https://vestiarium.vercel.app` (e `http://localhost:3000` para testar na sua máquina). Não precisa de URI de redirecionamento. Crie e copie o **ID do cliente** (termina em `.apps.googleusercontent.com`).
4. No Render, abra o serviço da API → **Environment** → adicione `GOOGLE_CLIENT_ID` com esse valor → **Save Changes** (o Render reinicia sozinho).
5. Confira: `curl https://vestiarium-api.onrender.com/auth/google/config` deve devolver `{"clientId":"...apps.googleusercontent.com"}` e o botão aparece na tela de login.

Como funciona: quem entra pelo Google com um e-mail já cadastrado cai na mesma conta (o Google confirma o e-mail). Quem é novo ganha uma conta com os catálogos iniciais e, em **Mais → Conta**, pode definir uma senha para também entrar por e-mail e senha.

## Se a primeira abertura demorar

O agendamento do GitHub atrasa ou pula execuções (em 16/12/2026 rodou uma vez no dia). Para manter a API acordada,
use um monitor externo, como o <https://cron-job.org>: chamada a `https://vestiarium-api.onrender.com/health` a cada
10 minutos, das 06h às 23h50.

## Melhorar foto com IA pela Cloudflare (opcional, cota gratuita)

1. Crie uma conta em <https://dash.cloudflare.com/sign-up>.
2. No painel, abra **Workers AI → Use REST API**: copie o **Account ID** e crie o token (**Create a Workers AI API Token**).
3. No Render, serviço da API → **Environment** → adicione `CLOUDFLARE_ACCOUNT_ID` e `CLOUDFLARE_API_TOKEN` → **Save Changes**.

Com as duas variáveis, o botão usa a Cloudflare (FLUX.2 klein) no lugar do Gemini. A cota gratuita é de 10.000 neurônios por dia.

## IA de texto (opcional, Gemini gratuito)

Com `GEMINI_API_KEY` no Render, o app preenche os detalhes da peça pela foto, sugere nome e dica de look, escolhe o
look de um dia e resume os lembretes da semana. Usa os modelos `gemini-3.1-flash-lite` e, se ele falhar,
`gemini-flash-lite-latest`, que têm cota gratuita (limite de 60 pedidos por hora por pessoa). No plano gratuito o
Google pode usar o que é enviado para melhorar os produtos dele.

## Melhorar foto com IA (opcional, Gemini)

O botão "Melhorar com IA" no cadastro de peça só aparece quando o servidor tem a chave do Gemini. A foto é enviada ao Google; a chave fica só no servidor (Render) e nunca vai ao navegador. Há limite de 20 pedidos por hora por pessoa para proteger a cota.

1. Abra <https://aistudio.google.com/apikey> com a conta Google e crie uma chave de API (**Create API key**).
2. No Render, serviço da API → **Environment** → adicione `GEMINI_API_KEY` com a chave → **Save Changes**.
3. Confira: `curl -H "Authorization: Bearer SEU_TOKEN" https://vestiarium-api.onrender.com/ai/photo/config` deve devolver `{"active":true}`.
4. Se aparecer "A cota gratuita do Gemini acabou", o plano gratuito não cobre modelos de imagem na sua conta. Ative a cobrança no projeto do Google (custa uns US$ 0,03 por foto) ou use só a foto padronizada. O modelo pode ser trocado com `GEMINI_MODELO`.
