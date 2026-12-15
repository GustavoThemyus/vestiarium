-- RN-14: o motor precisa saber se o ambiente da ocasiao e frio ou quente para propor a terceira peca.
ALTER TABLE ocasiao ADD COLUMN ambiente_termico VARCHAR(10) NOT NULL DEFAULT 'NEUTRO'
    CHECK (ambiente_termico IN ('FRIO', 'NEUTRO', 'QUENTE'));

-- Contas existentes: so as ocasioes do seed, pelo nome (se ela renomeou, ajusta na tela de ocasioes).
UPDATE ocasiao SET ambiente_termico = 'FRIO' WHERE lower(nome) IN ('escritório', 'escritorio');
UPDATE ocasiao SET ambiente_termico = 'QUENTE' WHERE lower(nome) = 'faculdade';
