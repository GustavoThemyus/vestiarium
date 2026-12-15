-- Fase 2: veredito entre duas pecas (RF-21). Par gravado com o menor id primeiro, sem duplicar.
CREATE TABLE veredito_par (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    peca_a_id  BIGINT      NOT NULL REFERENCES peca (id) ON DELETE CASCADE,
    peca_b_id  BIGINT      NOT NULL REFERENCES peca (id) ON DELETE CASCADE,
    veredito   VARCHAR(15) NOT NULL,
    CHECK (peca_a_id < peca_b_id),
    UNIQUE (usuario_id, peca_a_id, peca_b_id)
);
