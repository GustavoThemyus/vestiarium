# Vestiarium web (PWA)

Front mobile-first do guarda-roupa digital. Next.js (App Router), Tailwind, TanStack Query, React Hook Form + Zod.

## Rodar local
1. Banco e API na raiz do projeto: `docker compose up -d db` e `./mvnw spring-boot:run` (porta 8080).
2. Aqui: `cp .env.example .env.local` (so se a API nao estiver em `http://localhost:8080`), `npm install`, `npm run dev`.
3. Abrir `http://localhost:3000` e, no navegador, simular celular (360x800).

## Estado
- Pronto: login/registro, grade com filtros em camadas, cadastro rapido (foto, cor sugerida, categoria), detalhe/edicao,
  marcar como usada, catalogos e ocasioes editaveis, manifest e service worker.
- Pendente: guardar a foto no servidor (depende do bucket), montar look, agenda.
