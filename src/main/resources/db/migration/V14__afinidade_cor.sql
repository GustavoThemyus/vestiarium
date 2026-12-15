-- RN-22: o sistema aprende por contagem. Cada look usado soma 1 ao par de cores; cada recusa tira 1.
-- Com 3 confirmacoes o par vira preferencia APRENDIDA em preferencia_cor (o motor so le preferencia_cor).
CREATE TABLE afinidade_cor (
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    cor_a_id   BIGINT NOT NULL REFERENCES cor (id),
    cor_b_id   BIGINT NOT NULL REFERENCES cor (id),
    peso       INT    NOT NULL DEFAULT 0,
    PRIMARY KEY (usuario_id, cor_a_id, cor_b_id),
    CHECK (cor_a_id < cor_b_id)
);
