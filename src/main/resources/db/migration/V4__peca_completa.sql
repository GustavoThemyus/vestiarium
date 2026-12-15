-- Fase 1: atributos completos da peca (RF-05, RF-06). Tudo alem de categoria e slot e opcional (RF-09).
ALTER TABLE peca
    ADD COLUMN categoria_id         BIGINT REFERENCES categoria (id),
    ADD COLUMN formalidade          INT CHECK (formalidade BETWEEN 1 AND 5),
    ADD COLUMN faixa_termica        INT CHECK (faixa_termica BETWEEN 1 AND 5),
    ADD COLUMN cor_primaria_id      BIGINT REFERENCES cor (id),
    ADD COLUMN cor_secundaria_id    BIGINT REFERENCES cor (id),
    ADD COLUMN estampa_id           BIGINT REFERENCES estampa (id),
    ADD COLUMN tecido_id            BIGINT REFERENCES tecido (id),
    ADD COLUMN comprimento_manga_id BIGINT REFERENCES comprimento_manga (id),
    ADD COLUMN comprimento_peca     VARCHAR(30),
    ADD COLUMN marca                VARCHAR(80),
    ADD COLUMN veste_sozinha        BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN vezes_usada          INT     NOT NULL DEFAULT 0,
    ADD COLUMN ultimo_uso           DATE;

CREATE INDEX idx_peca_usuario_disponivel ON peca (usuario_id, disponivel);
CREATE INDEX idx_peca_usuario_categoria ON peca (usuario_id, categoria_id);
CREATE INDEX idx_peca_usuario_slot ON peca (usuario_id, slot);
