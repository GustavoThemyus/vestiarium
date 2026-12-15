-- Preferencia entre duas cores (RN-21). Par gravado com o menor id primeiro, sem duplicar.
-- Nesta fase so recebe o seed inicial; a API e o aprendizado chegam nas fases 3 e 4.
CREATE TABLE preferencia_cor (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    cor_a_id   BIGINT      NOT NULL REFERENCES cor (id),
    cor_b_id   BIGINT      NOT NULL REFERENCES cor (id),
    veredito   VARCHAR(15) NOT NULL,
    peso       INT         NOT NULL DEFAULT 0,
    origem     VARCHAR(10) NOT NULL,
    CHECK (cor_a_id < cor_b_id),
    UNIQUE (usuario_id, cor_a_id, cor_b_id)
);
