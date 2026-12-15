-- Novos itens do catalogo inicial para contas que ja existem (contas novas recebem pelo SeedInicialService).
-- O NOT EXISTS evita duplicar quando a usuaria ja criou um item com o mesmo nome.
INSERT INTO cor (usuario_id, nome, hex, neutra)
SELECT u.id, v.nome, v.hex, v.neutra
FROM usuario u
CROSS JOIN (VALUES ('Cinza claro', '#D3D3D3', TRUE),
                   ('Grafite', '#383E42', TRUE),
                   ('Rosé', '#E3AEA9', FALSE)) AS v (nome, hex, neutra)
WHERE NOT EXISTS (SELECT 1 FROM cor c WHERE c.usuario_id = u.id AND lower(c.nome) = lower(v.nome));

INSERT INTO estampa (usuario_id, nome)
SELECT u.id, v.nome
FROM usuario u
CROSS JOIN (VALUES ('Lisa'), ('Mesclada')) AS v (nome)
WHERE NOT EXISTS (SELECT 1 FROM estampa e WHERE e.usuario_id = u.id AND lower(e.nome) = lower(v.nome));

INSERT INTO comprimento_manga (usuario_id, nome, ordem)
SELECT u.id, 'Não se enquadra', (SELECT COALESCE(MAX(m.ordem), 0) + 1 FROM comprimento_manga m WHERE m.usuario_id = u.id)
FROM usuario u
WHERE NOT EXISTS (SELECT 1 FROM comprimento_manga m
                  WHERE m.usuario_id = u.id AND lower(m.nome) = lower('Não se enquadra'));

-- "Pode ser usada sozinha" nao se aplica a calca, calcado, bolsa e acessorio.
ALTER TABLE peca ADD COLUMN sozinha_nao_se_aplica BOOLEAN NOT NULL DEFAULT FALSE;

-- Pecas que ja existem nessas posicoes: marca "nao se aplica" e preenche a manga que estava vazia.
UPDATE peca
SET sozinha_nao_se_aplica = TRUE,
    veste_sozinha         = TRUE
WHERE slot IN ('BASE', 'CALCADO', 'BOLSA', 'ACESSORIO');

UPDATE peca p
SET comprimento_manga_id = (SELECT m.id FROM comprimento_manga m
                            WHERE m.usuario_id = p.usuario_id AND lower(m.nome) = lower('Não se enquadra'))
WHERE p.slot IN ('BASE', 'CALCADO', 'BOLSA', 'ACESSORIO') AND p.comprimento_manga_id IS NULL;
