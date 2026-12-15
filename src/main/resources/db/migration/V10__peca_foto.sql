-- Fotos das pecas guardadas no proprio Postgres (JPEG ate 300 KB, enviado ja comprimido pelo celular).
-- Sem FK em peca: a URL fica em peca.foto_url e a linha e apagada pelo servico ao trocar/excluir.
CREATE TABLE peca_foto (
    id         UUID PRIMARY KEY,
    usuario_id BIGINT       NOT NULL REFERENCES usuario (id),
    tipo       VARCHAR(30)  NOT NULL,
    conteudo   BYTEA        NOT NULL,
    criada_em  TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_peca_foto_usuario ON peca_foto (usuario_id);
