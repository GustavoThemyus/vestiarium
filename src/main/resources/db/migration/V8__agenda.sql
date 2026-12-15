-- Fase 2: agenda de looks por data (RF-27). Uma linha por usuario e dia (RN-08: nao reserva peca hoje).
CREATE TABLE agenda (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    data       DATE   NOT NULL,
    look_id    BIGINT NOT NULL REFERENCES look (id) ON DELETE CASCADE,
    UNIQUE (usuario_id, data)
);

CREATE TABLE agenda_ocasiao (
    agenda_id  BIGINT NOT NULL REFERENCES agenda (id) ON DELETE CASCADE,
    ocasiao_id BIGINT NOT NULL REFERENCES ocasiao (id),
    PRIMARY KEY (agenda_id, ocasiao_id)
);
