-- Fase 2: looks (RF-18..22). A ocasiao saiu do look: um look pode servir a mais de uma.
CREATE TABLE look (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    nome       VARCHAR(120),
    favorito   BOOLEAN     NOT NULL DEFAULT FALSE,
    incompleto BOOLEAN     NOT NULL DEFAULT FALSE,
    criado_em  TIMESTAMP   NOT NULL DEFAULT now()
);
CREATE INDEX idx_look_usuario ON look (usuario_id);

CREATE TABLE look_ocasiao (
    look_id    BIGINT NOT NULL REFERENCES look (id) ON DELETE CASCADE,
    ocasiao_id BIGINT NOT NULL REFERENCES ocasiao (id),
    PRIMARY KEY (look_id, ocasiao_id)
);

-- Excluir a peca remove a linha; o servico marca antes o look como incompleto (RN-26).
CREATE TABLE look_item (
    id      BIGSERIAL PRIMARY KEY,
    look_id BIGINT      NOT NULL REFERENCES look (id) ON DELETE CASCADE,
    peca_id BIGINT      NOT NULL REFERENCES peca (id) ON DELETE CASCADE,
    slot    VARCHAR(20) NOT NULL,
    UNIQUE (look_id, peca_id)
);
CREATE INDEX idx_look_item_peca ON look_item (peca_id);
