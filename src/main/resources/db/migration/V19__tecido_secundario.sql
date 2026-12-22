-- Segundo tecido opcional da peça. tecido_id é o de maior concentração; este é o seguinte.
ALTER TABLE peca ADD COLUMN tecido_secundario_id BIGINT REFERENCES tecido (id);
