package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class LookRepository {

    public record LookRow(Long id, String name, boolean favorite, boolean incomplete, LocalDateTime createdOn) {
    }

    public record ItemRow(Long lookId, Long pieceId, Slot slot) {
    }

    private final JdbcClient jdbc;

    public LookRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private static LookRow row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new LookRow(rs.getLong("id"), rs.getString("nome"), rs.getBoolean("favorito"),
                rs.getBoolean("incompleto"), rs.getTimestamp("criado_em").toLocalDateTime());
    }

    public Long insert(Long userId, String name) {
        return jdbc.sql("INSERT INTO look (usuario_id, nome) VALUES (:u, :n) RETURNING id")
                .param("u", userId).param("n", name).query(Long.class).single();
    }

    /** Editing with a valid composition takes the look out of the "incomplete" state (RN-26). */
    public int update(Long userId, Long id, String name) {
        return jdbc.sql("UPDATE look SET nome = :n, incompleto = FALSE WHERE usuario_id = :u AND id = :id")
                .param("n", name).param("u", userId).param("id", id).update();
    }

    public Optional<LookRow> find(Long userId, Long id) {
        return jdbc.sql("SELECT * FROM look WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).query(LookRepository::row).optional();
    }

    public List<LookRow> list(Long userId, boolean favoritesOnly) {
        return jdbc.sql("SELECT * FROM look WHERE usuario_id = :u" + (favoritesOnly ? " AND favorito" : "")
                        + " ORDER BY id DESC")
                .param("u", userId).query(LookRepository::row).list();
    }

    public List<LookRow> findMany(Long userId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT * FROM look WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", userId).param("ids", ids).query(LookRepository::row).list();
    }

    public int setFavorite(Long userId, Long id, boolean favorite) {
        return jdbc.sql("UPDATE look SET favorito = :f WHERE usuario_id = :u AND id = :id")
                .param("f", favorite).param("u", userId).param("id", id).update();
    }

    public int remove(Long userId, Long id) {
        return jdbc.sql("DELETE FROM look WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).update();
    }

    public void replaceItems(Long lookId, List<ItemRow> items) {
        jdbc.sql("DELETE FROM look_item WHERE look_id = :l").param("l", lookId).update();
        for (ItemRow i : items) {
            jdbc.sql("INSERT INTO look_item (look_id, peca_id, slot) VALUES (:l, :p, :s)")
                    .param("l", lookId).param("p", i.pieceId()).param("s", i.slot().name()).update();
        }
    }

    public void replaceOccasions(Long lookId, Collection<Long> occasionIds) {
        jdbc.sql("DELETE FROM look_ocasiao WHERE look_id = :l").param("l", lookId).update();
        for (Long o : occasionIds) {
            jdbc.sql("INSERT INTO look_ocasiao (look_id, ocasiao_id) VALUES (:l, :o)")
                    .param("l", lookId).param("o", o).update();
        }
    }

    public List<ItemRow> items(Collection<Long> lookIds) {
        if (lookIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT look_id, peca_id, slot FROM look_item WHERE look_id IN (:ids) ORDER BY id")
                .param("ids", lookIds)
                .query((rs, i) -> new ItemRow(rs.getLong(1), rs.getLong(2), Slot.valueOf(rs.getString(3))))
                .list();
    }

    public Map<Long, List<Long>> occasions(Collection<Long> lookIds) {
        Map<Long, List<Long>> map = new HashMap<>();
        if (lookIds.isEmpty()) {
            return map;
        }
        jdbc.sql("SELECT look_id, ocasiao_id FROM look_ocasiao WHERE look_id IN (:ids) ORDER BY ocasiao_id")
                .param("ids", lookIds)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2))).list()
                .forEach(e -> map.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
        return map;
    }

    public long countOccasions(Long userId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return 0;
        }
        return jdbc.sql("SELECT count(*) FROM ocasiao WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", userId).param("ids", ids).query(Long.class).single();
    }

    /** The user's looks that contain the piece (RF-08, RN-26). */
    public List<LookRow> looksWithPiece(Long userId, Long pieceId) {
        return jdbc.sql("SELECT l.* FROM look l JOIN look_item i ON i.look_id = l.id "
                        + "WHERE l.usuario_id = :u AND i.peca_id = :p ORDER BY l.id")
                .param("u", userId).param("p", pieceId).query(LookRepository::row).list();
    }

    public void markIncomplete(Collection<Long> lookIds) {
        if (lookIds.isEmpty()) {
            return;
        }
        jdbc.sql("UPDATE look SET incompleto = TRUE WHERE id IN (:ids)").param("ids", lookIds).update();
    }
}
