-- Tecido "Couro legítimo" para contas que já existem (contas novas recebem pelo SeedInicialService).
INSERT INTO tecido (usuario_id, nome)
SELECT u.id, 'Couro legítimo'
FROM usuario u
WHERE NOT EXISTS (SELECT 1 FROM tecido t WHERE t.usuario_id = u.id AND lower(t.nome) = lower('Couro legítimo'));
