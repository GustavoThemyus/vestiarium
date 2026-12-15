-- Fase 1: etiquetas livres (RF-07).
CREATE TABLE etiqueta (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    nome       VARCHAR(60) NOT NULL
);
CREATE UNIQUE INDEX uq_etiqueta_nome ON etiqueta (usuario_id, lower(nome));

CREATE TABLE peca_etiqueta (
    peca_id     BIGINT NOT NULL REFERENCES peca (id) ON DELETE CASCADE,
    etiqueta_id BIGINT NOT NULL REFERENCES etiqueta (id) ON DELETE CASCADE,
    PRIMARY KEY (peca_id, etiqueta_id)
);
CREATE INDEX idx_peca_etiqueta_etiqueta ON peca_etiqueta (etiqueta_id);
