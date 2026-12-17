package io.github.gustavothemyus.vestiarium.ai;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TasteRepository {

    public record Note(Long id, String text) {
    }

    private final JdbcClient jdbc;

    public TasteRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Note> list(Long userId) {
        return jdbc.sql("SELECT id, nota FROM gosto_ia WHERE usuario_id = :u ORDER BY id")
                .param("u", userId).query((rs, i) -> new Note(rs.getLong(1), rs.getString(2))).list();
    }

    public void add(Long userId, String text) {
        jdbc.sql("INSERT INTO gosto_ia (usuario_id, nota) VALUES (:u, :n)").param("u", userId).param("n", text).update();
    }

    public int remove(Long userId, Long id) {
        return jdbc.sql("DELETE FROM gosto_ia WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).update();
    }

    public void clear(Long userId) {
        jdbc.sql("DELETE FROM gosto_ia WHERE usuario_id = :u").param("u", userId).update();
    }
}
