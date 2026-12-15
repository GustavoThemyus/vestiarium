-- Fase 0: peca minima. A Fase 1 adiciona os catalogos e os demais atributos.
CREATE TABLE peca (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT       NOT NULL REFERENCES usuario (id),
    nome       VARCHAR(120),
    slot       VARCHAR(20)  NOT NULL,
    foto_url   VARCHAR(500),
    disponivel BOOLEAN      NOT NULL DEFAULT TRUE,
    criada_em  TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_peca_usuario ON peca (usuario_id);
