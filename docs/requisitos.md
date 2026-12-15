# Vestiarium: ajustes sobre o levantamento de requisitos

Base: "Guarda-Roupa Digital — Levantamento de Requisitos" (PDF, 24/09/2026). Este arquivo registra o que a cliente (Fernanda) mudou. Onde nada aparece aqui, vale o PDF.

## Decisões
- Front: PWA Next.js, mobile-first (pasta `web/`). Backend Spring Boot na raiz.
- Enums fixos no código: `Slot`, `Veredito`, `OrigemPreferencia`. O resto (categoria, estampa, tecido, cor, comprimento de manga, ocasião) é catálogo criado e editado por ela no app, em tabelas.
- Sem IA por enquanto. O "aprendizado" é contagem de preferência (RN-22). Uma IA agêntica com a API gratuita do Gemini só será avaliada depois que o app inteiro estiver pronto.
- Bolsa e acessório são slots separados (RN-03): 1 bolsa, até 3 acessórios.

## Prioridades (MoSCoW)
| RF | Antes | Agora |
|---|---|---|
| RF-11 sugerir cor primária pela foto | M | **M** (obrigatório) |
| RF-21 veredito entre duas peças | M | **M** (obrigatório) |
| RF-22 look favorito | C | **C** (opcional, por último) |
| RF-25 temperatura do dia | C | **C** (opcional, Fase 4) |
| RF-28 estatística de uso | M | **M** (obrigatório) |

## Gosto pessoal da Fernanda (seed inicial de `preferencia_cor`)
- Gosta: branco com azul; vinho com azul-marinho.
- Não gosta: preto com vermelho (elimina o look inteiro, RN-20).
- A sugestão considera só peças limpas (disponíveis), a ocasião e essas preferências.

## Fases
0 Fundação, 1 Catálogo, 2 Look e uso (com deploy), 3 Sugestão por regras, 4 Refino (clima e aprendizado). Detalhes no roadmap do PDF.
