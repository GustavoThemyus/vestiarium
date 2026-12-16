package io.github.gustavothemyus.vestiarium.photo;

import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Stores the photo in a Postgres table. The app already sends a JPEG of up to 300 KB (RNF-04), so 300 pieces
 * take about 90 MB and need no separate bucket. The API serves it at GET /fotos/{id} with a long cache.
 */
@Component
public class DatabasePhotoStorage implements PhotoStorage {

    public record Image(String type, byte[] content) {
    }

    private static final Logger log = LoggerFactory.getLogger(DatabasePhotoStorage.class);

    private final JdbcClient jdbc;
    private final String prefix;

    public DatabasePhotoStorage(JdbcClient jdbc, @Value("${vestiarium.public-url}") String apiPublicUrl) {
        this.jdbc = jdbc;
        this.prefix = apiPublicUrl.replaceAll("/+$", "") + "/fotos/";
    }

    @Override
    public String upload(Long userId, byte[] bytes, String contentType) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO peca_foto (id, usuario_id, tipo, conteudo) VALUES (:id, :u, :t, :c)")
                .param("id", id).param("u", userId).param("t", contentType).param("c", bytes).update();
        return prefix + id;
    }

    @Override
    public void removeItem(String url) {
        idOfThe(url).ifPresent(id -> {
            try {
                jdbc.sql("DELETE FROM peca_foto WHERE id = :id").param("id", id).update();
            } catch (RuntimeException e) {
                log.warn("Nao consegui apagar a foto antiga: {}", e.getMessage());
            }
        });
    }

    public Optional<Image> find(UUID id) {
        return jdbc.sql("SELECT tipo, conteudo FROM peca_foto WHERE id = :id").param("id", id)
                .query((rs, i) -> new Image(rs.getString(1), rs.getBytes(2))).optional();
    }

    private Optional<UUID> idOfThe(String url) {
        if (url == null || !url.startsWith(prefix)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(url.substring(prefix.length())));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
