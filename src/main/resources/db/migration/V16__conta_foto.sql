-- Foto de perfil: a URL aponta para a mesma tabela peca_foto (ou para o bucket) usada pelas pecas.
ALTER TABLE usuario ADD COLUMN foto_url VARCHAR(500);
