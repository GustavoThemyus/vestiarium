# Vestiarium

Guarda-roupa digital para decidir o que vestir. Você fotografa as peças pelo celular, o app recorta o fundo, monta os
looks e organiza a semana, respeitando o dress code de cada ocasião, o clima e o seu gosto de cores.

**[Abrir o app](https://vestiarium.vercel.app)** · [API](https://vestiarium-api.onrender.com/health) ·
[Guia de publicação](docs/deploy.md) · [Requisitos](docs/requisitos.md)

A API roda em plano gratuito e dorme quando fica parada: o primeiro acesso do dia pode demorar cerca de um minuto.

## Telas

| Peças | Cadastro com foto | Montar look | Sugestões |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/pecas.jpg" width="200" alt="Grade de peças do guarda-roupa"> | <img src="docs/screenshots/nova-peca.jpg" width="200" alt="Peça nova já recortada do fundo"> | <img src="docs/screenshots/montar.jpg" width="200" alt="Montagem de um look com prévia"> | <img src="docs/screenshots/sugestoes.jpg" width="200" alt="Sugestão de look para o escritório, ordenada pelo gosto da pessoa"> |

| Agenda | A IA escolhe o dia | Dica de look | Tema escuro |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/agenda.jpg" width="200" alt="Agenda com os looks da semana e a previsão do tempo de cada dia"> | <img src="docs/screenshots/escolha-ia.jpg" width="200" alt="IA escolhendo um look e explicando o motivo"> | <img src="docs/screenshots/dica.jpg" width="200" alt="Dica de uso de um look"> | <img src="docs/screenshots/escuro.jpg" width="200" alt="Grade de peças no tema escuro"> |

| Treinar a IA por chat | Tela Mais |
|:---:|:---:|
| <img src="docs/screenshots/treino-ia.jpg" width="200" alt="Conversa com a IA e as notas de gosto que ela aprendeu"> | <img src="docs/screenshots/mais.jpg" width="200" alt="Tela Mais, com ícones em cada opção"> |

As imagens usam um guarda-roupa de demonstração, com peças desenhadas.

## O que o app faz

**Peças**
- Cadastro pela câmera ou galeria, com recorte do fundo feito no próprio aparelho (modelo U²-Netp) e foto
  padronizada de até 300 KB.
- Cor sugerida pela foto, filtros combináveis, etiquetas e controle do que está disponível ou em uso.
- Categorias, cores, estampas, tecidos, mangas e ocasiões editáveis.
- Peça com tecido misto: um tecido principal e um secundário opcional, em ordem de quantidade.

**Looks**
- Montagem manual com regras de composição (peça única, uma bolsa, até três acessórios).
- Sugestão por regras: dress code da ocasião, temperatura, terceira peça e combinação de cores.
- Aprendizado por contagem: o que você aceita ou recusa muda a pontuação das próximas sugestões.
- Favoritos, registro de uso e estatísticas.

**Agenda**
- Um look por dia, com aviso de peças indisponíveis.
- Previsão do tempo de cada dia (opcional, fica salva no aparelho): a máxima e a mínima aparecem ao lado da data, e as
  sugestões e a IA levam o clima em conta. Vem do Open-Meteo, direto do navegador, com a localização arredondada.

**IA (opcional)**
- Preenche os detalhes da peça pela foto, sugere nome e dica de look, escolhe o look de um dia e resume os
  lembretes da semana (Google Gemini). A escolha do dia e os lembretes consideram a previsão do tempo quando ela está ligada.
- Treino por chat: a IA pergunta sobre o seu estilo, anota o que você disse (você vê e apaga cada nota) e usa isso
  na dica do look, na escolha do dia e na ordem das sugestões (botão "Ordenar pelo meu gosto", com o motivo de
  cada look). Cores e regras continuam calculadas pelo app. Atalhos para o treino ficam ao lado dos botões de IA.
- Refaz a foto da peça como foto de catálogo (FLUX.2 klein, na Cloudflare).
- Sem as chaves, os botões não aparecem e o resto funciona igual.

**Geral**
- PWA instalável no celular, em português e inglês, com tema claro e escuro e ícones (Lucide) nos botões e nos menus.
- Conta com e-mail e senha (e com Google, quando configurado).

## Tecnologias

| Parte | Usa |
|---|---|
| App | Next.js 16, React 19, TypeScript, Tailwind CSS 4, TanStack Query, React Hook Form, Zod, ONNX Runtime Web |
| API | Java 21, Spring Boot 4, Spring Security com JWT, JPA, Flyway |
| Banco | PostgreSQL 16 |
| Testes | JUnit e Testcontainers |
| Hospedagem | Vercel (app), Render (API), Neon (banco) |

## Rodar na sua máquina

Precisa de Java 21, Node 20 ou mais novo e Docker.

```bash
docker compose up -d db
```

```bash
./mvnw spring-boot:run
```

Em outro terminal:

```bash
cd web && npm install && npm run dev
```

Abra <http://localhost:3000>. A API responde em <http://localhost:8080>.

### Variáveis opcionais

| Variável | Para quê |
|---|---|
| `GEMINI_API_KEY` | Recursos de IA por texto |
| `CLOUDFLARE_ACCOUNT_ID`, `CLOUDFLARE_API_TOKEN` | Foto refeita por IA |
| `GOOGLE_CLIENT_ID` | Entrar com Google |

No plano gratuito do Gemini, o Google pode usar o que é enviado para melhorar os produtos dele.

### Testes

```bash
./mvnw test
```

## Organização

```
src/       API, separada por funcionalidade (piece, look, suggestion, schedule, ai...)
web/       app (PWA)
docs/      requisitos, publicação e telas
design/    arte e gerador dos ícones
```

O código está em inglês; o banco de dados, em português.

## Licença

[MIT](LICENSE)
