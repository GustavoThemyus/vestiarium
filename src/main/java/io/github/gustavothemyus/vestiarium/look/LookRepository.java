package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.peca.Slot;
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

    public record LookLinha(Long id, String nome, boolean favorito, boolean incompleto, LocalDateTime criadoEm) {
    }

    public record ItemLinha(Long lookId, Long pecaId, Slot slot) {
    }

    private final JdbcClient jdbc;

    public LookRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private static LookLinha linha(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new LookLinha(rs.getLong("id"), rs.getString("nome"), rs.getBoolean("favorito"),
                rs.getBoolean("incompleto"), rs.getTimestamp("criado_em").toLocalDateTime());
    }

    public Long inserir(Long usuarioId, String nome) {
        return jdbc.sql("INSERT INTO look (usuario_id, nome) VALUES (:u, :n) RETURNING id")
                .param("u", usuarioId).param("n", nome).query(Long.class).single();
    }

    /** Editar com uma composicao valida tira o look do estado "incompleto" (RN-26). */
    public int atualizar(Long usuarioId, Long id, String nome) {
        return jdbc.sql("UPDATE look SET nome = :n, incompleto = FALSE WHERE usuario_id = :u AND id = :id")
                .param("n", nome).param("u", usuarioId).param("id", id).update();
    }

    public Optional<LookLinha> buscar(Long usuarioId, Long id) {
        return jdbc.sql("SELECT * FROM look WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id).query(LookRepository::linha).optional();
    }

    public List<LookLinha> listar(Long usuarioId, boolean somenteFavoritos) {
        return jdbc.sql("SELECT * FROM look WHERE usuario_id = :u" + (somenteFavoritos ? " AND favorito" : "")
                        + " ORDER BY id DESC")
                .param("u", usuarioId).query(LookRepository::linha).list();
    }

    public List<LookLinha> buscarVarios(Long usuarioId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT * FROM look WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", usuarioId).param("ids", ids).query(LookRepository::linha).list();
    }

    public int definirFavorito(Long usuarioId, Long id, boolean favorito) {
        return jdbc.sql("UPDATE look SET favorito = :f WHERE usuario_id = :u AND id = :id")
                .param("f", favorito).param("u", usuarioId).param("id", id).update();
    }

    public int excluir(Long usuarioId, Long id) {
        return jdbc.sql("DELETE FROM look WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id).update();
    }

    public void substituirItens(Long lookId, List<ItemLinha> itens) {
        jdbc.sql("DELETE FROM look_item WHERE look_id = :l").param("l", lookId).update();
        for (ItemLinha i : itens) {
            jdbc.sql("INSERT INTO look_item (look_id, peca_id, slot) VALUES (:l, :p, :s)")
                    .param("l", lookId).param("p", i.pecaId()).param("s", i.slot().name()).update();
        }
    }

    public void substituirOcasioes(Long lookId, Collection<Long> ocasiaoIds) {
        jdbc.sql("DELETE FROM look_ocasiao WHERE look_id = :l").param("l", lookId).update();
        for (Long o : ocasiaoIds) {
            jdbc.sql("INSERT INTO look_ocasiao (look_id, ocasiao_id) VALUES (:l, :o)")
                    .param("l", lookId).param("o", o).update();
        }
    }

    public List<ItemLinha> itens(Collection<Long> lookIds) {
        if (lookIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT look_id, peca_id, slot FROM look_item WHERE look_id IN (:ids) ORDER BY id")
                .param("ids", lookIds)
                .query((rs, i) -> new ItemLinha(rs.getLong(1), rs.getLong(2), Slot.valueOf(rs.getString(3))))
                .list();
    }

    public Map<Long, List<Long>> ocasioes(Collection<Long> lookIds) {
        Map<Long, List<Long>> mapa = new HashMap<>();
        if (lookIds.isEmpty()) {
            return mapa;
        }
        jdbc.sql("SELECT look_id, ocasiao_id FROM look_ocasiao WHERE look_id IN (:ids) ORDER BY ocasiao_id")
                .param("ids", lookIds)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2))).list()
                .forEach(e -> mapa.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
        return mapa;
    }

    public long contarOcasioes(Long usuarioId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return 0;
        }
        return jdbc.sql("SELECT count(*) FROM ocasiao WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", usuarioId).param("ids", ids).query(Long.class).single();
    }

    /** Looks do usuario que contem a peca (RF-08, RN-26). */
    public List<LookLinha> looksComPeca(Long usuarioId, Long pecaId) {
        return jdbc.sql("SELECT l.* FROM look l JOIN look_item i ON i.look_id = l.id "
                        + "WHERE l.usuario_id = :u AND i.peca_id = :p ORDER BY l.id")
                .param("u", usuarioId).param("p", pecaId).query(LookRepository::linha).list();
    }

    public void marcarIncompletos(Collection<Long> lookIds) {
        if (lookIds.isEmpty()) {
            return;
        }
        jdbc.sql("UPDATE look SET incompleto = TRUE WHERE id IN (:ids)").param("ids", lookIds).update();
    }
}
