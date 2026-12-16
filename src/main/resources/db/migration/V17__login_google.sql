-- Login com Google: o "sub" identifica a conta no Google (nunca muda, ao contrario do e-mail).
-- Conta criada pelo Google nao tem senha escolhida; ela pode definir uma depois, sem a senha atual.
ALTER TABLE usuario ADD COLUMN google_sub VARCHAR(64) UNIQUE;
ALTER TABLE usuario ADD COLUMN senha_definida BOOLEAN NOT NULL DEFAULT TRUE;
