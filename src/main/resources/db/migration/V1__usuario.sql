CREATE TABLE usuario (
    id         BIGSERIAL PRIMARY KEY,
    email      VARCHAR(255) NOT NULL UNIQUE,
    senha_hash VARCHAR(100) NOT NULL,
    nome       VARCHAR(120) NOT NULL,
    criado_em  TIMESTAMP    NOT NULL DEFAULT now()
);
