-- Fase 1: catalogos editaveis pela usuaria (RN-25: nunca apagados, so desativados).
CREATE TABLE categoria (
    id          BIGSERIAL PRIMARY KEY,
    usuario_id  BIGINT      NOT NULL REFERENCES usuario (id),
    nome        VARCHAR(80) NOT NULL,
    slot_padrao VARCHAR(20) NOT NULL,
    ativo       BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX uq_categoria_nome ON categoria (usuario_id, lower(nome));

CREATE TABLE cor (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    nome       VARCHAR(80) NOT NULL,
    hex        VARCHAR(7)  NOT NULL,
    neutra     BOOLEAN     NOT NULL DEFAULT FALSE,
    ativo      BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX uq_cor_nome ON cor (usuario_id, lower(nome));

CREATE TABLE estampa (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    nome       VARCHAR(80) NOT NULL,
    ativo      BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX uq_estampa_nome ON estampa (usuario_id, lower(nome));

CREATE TABLE tecido (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    nome       VARCHAR(80) NOT NULL,
    ativo      BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX uq_tecido_nome ON tecido (usuario_id, lower(nome));

CREATE TABLE comprimento_manga (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id),
    nome       VARCHAR(80) NOT NULL,
    ordem      INT         NOT NULL,
    ativo      BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX uq_comprimento_manga_nome ON comprimento_manga (usuario_id, lower(nome));

CREATE TABLE ocasiao (
    id                    BIGSERIAL PRIMARY KEY,
    usuario_id            BIGINT      NOT NULL REFERENCES usuario (id),
    nome                  VARCHAR(80) NOT NULL,
    formalidade_minima    SMALLINT    NOT NULL CHECK (formalidade_minima BETWEEN 1 AND 5),
    exige_calcado_fechado BOOLEAN     NOT NULL DEFAULT FALSE,
    ativo                 BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX uq_ocasiao_nome ON ocasiao (usuario_id, lower(nome));

CREATE TABLE ocasiao_categoria_proibida (
    ocasiao_id   BIGINT NOT NULL REFERENCES ocasiao (id) ON DELETE CASCADE,
    categoria_id BIGINT NOT NULL REFERENCES categoria (id),
    PRIMARY KEY (ocasiao_id, categoria_id)
);
