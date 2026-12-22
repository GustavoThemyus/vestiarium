-- Tecidos "Poliéster" e "Tule" para contas que já existem (contas novas recebem pelo SeedInicialService).
INSERT INTO tecido (usuario_id, nome)
SELECT u.id, novo.nome
FROM usuario u
CROSS JOIN (VALUES ('Poliéster'), ('Tule')) AS novo (nome)
WHERE NOT EXISTS (SELECT 1 FROM tecido t WHERE t.usuario_id = u.id AND lower(t.nome) = lower(novo.nome));
