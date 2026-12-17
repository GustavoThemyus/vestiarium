-- Treino da IA por chat: notas curtas sobre o gosto da pessoa, escritas pela IA a partir do que ela disse.
-- Entram nos pedidos de dica, escolha do dia e ordem das sugestoes. A pessoa pode apagar cada nota.
CREATE TABLE gosto_ia (
    id         BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT       NOT NULL REFERENCES usuario (id),
    nota       VARCHAR(200) NOT NULL,
    criado_em  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_gosto_ia_usuario ON gosto_ia (usuario_id, id);
