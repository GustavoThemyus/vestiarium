-- "Exige calçado fechado" (RN-10) deixa de adivinhar pelo nome: a categoria diz se o calçado é aberto.
ALTER TABLE categoria ADD COLUMN calcado_aberto BOOLEAN NOT NULL DEFAULT FALSE;

-- Mantém o comportamento de hoje: calçados que o app já tratava como abertos pelo nome.
UPDATE categoria
SET calcado_aberto = TRUE
WHERE slot_padrao = 'CALCADO'
  AND (translate(lower(nome), 'áàâãäéèêëíìîïóòôõöúùûüç', 'aaaaaeeeeiiiiooooouuuuc') LIKE '%sandalia%'
    OR lower(nome) LIKE '%chinelo%' OR lower(nome) LIKE '%rasteira%' OR lower(nome) LIKE '%papete%'
    OR lower(nome) LIKE '%tamanco%' OR lower(nome) LIKE '%slide%' OR lower(nome) LIKE '%havaianas%'
    OR lower(nome) LIKE '%mule%' OR lower(nome) LIKE '%peep toe%');
