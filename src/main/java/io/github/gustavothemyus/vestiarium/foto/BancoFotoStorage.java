package io.github.gustavothemyus.vestiarium.foto;

import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Guarda a foto numa tabela do Postgres. A tela ja entrega JPEG de ate 300 KB (RNF-04), entao 300 pecas
 * ocupam cerca de 90 MB, e nao depende de bucket pago. A API serve em GET /fotos/{id} com cache longo.
 */
public class BancoFotoStorage implements FotoStorage {

    public record Imagem(String tipo, byte[] conteudo) {
    }

    private static final Logger log = LoggerFactory.getLogger(BancoFotoStorage.class);

    private final JdbcClient jdbc;
    private final String prefixo;

    public BancoFotoStorage(JdbcClient jdbc, String urlPublicaDaApi) {
        this.jdbc = jdbc;
        this.prefixo = urlPublicaDaApi.replaceAll("/+$", "") + "/fotos/";
    }

    @Override
    public String enviar(Long usuarioId, byte[] bytes, String contentType) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO peca_foto (id, usuario_id, tipo, conteudo) VALUES (:id, :u, :t, :c)")
                .param("id", id).param("u", usuarioId).param("t", contentType).param("c", bytes).update();
        return prefixo + id;
    }

    @Override
    public void remover(String url) {
        idDa(url).ifPresent(id -> {
            try {
                jdbc.sql("DELETE FROM peca_foto WHERE id = :id").param("id", id).update();
            } catch (RuntimeException e) {
                log.warn("Nao consegui apagar a foto antiga: {}", e.getMessage());
            }
        });
    }

    public Optional<Imagem> buscar(UUID id) {
        return jdbc.sql("SELECT tipo, conteudo FROM peca_foto WHERE id = :id").param("id", id)
                .query((rs, i) -> new Imagem(rs.getString(1), rs.getBytes(2))).optional();
    }

    private Optional<UUID> idDa(String url) {
        if (url == null || !url.startsWith(prefixo)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(url.substring(prefixo.length())));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
