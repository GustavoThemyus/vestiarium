package io.github.gustavothemyus.vestiarium.catalog;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * JDBC access to the five catalogs. The table name comes from {@link CatalogType} (closed list), values are
 * always passed as parameters. Every query filters by user (RNF-06).
 */
@Repository
public class CatalogRepository {

    private final JdbcClient jdbc;

    public CatalogRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<CatalogResponse> list(CatalogType type, Long userId, boolean includeInactiveOnes) {
        String order = type == CatalogType.SLEEVE_LENGTH ? "ordem, id" : "lower(nome)";
        String sql = "SELECT * FROM " + type.table() + " WHERE usuario_id = :u"
                + (includeInactiveOnes ? "" : " AND ativo") + " ORDER BY " + order;
        return jdbc.sql(sql).param("u", userId).query((rs, i) -> mapRow(type, rs)).list();
    }

    public Optional<CatalogResponse> find(CatalogType type, Long userId, Long id) {
        return jdbc.sql("SELECT * FROM " + type.table() + " WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id)
                .query((rs, i) -> mapRow(type, rs)).optional();
    }

    public int nextSleeveOrder(Long userId) {
        return jdbc.sql("SELECT COALESCE(MAX(ordem), 0) + 1 FROM comprimento_manga WHERE usuario_id = :u")
                .param("u", userId).query(Integer.class).single();
    }

    public Long insert(CatalogType type, Long userId, CatalogRequest r) {
        var stmt = switch (type) {
            case CATEGORY -> jdbc.sql("INSERT INTO categoria (usuario_id, nome, slot_padrao, calcado_aberto) "
                            + "VALUES (:u, :nome, :slot, :aberto) RETURNING id")
                    .param("slot", r.defaultSlot().name()).param("aberto", Boolean.TRUE.equals(r.openFootwear()));
            case COLOR -> jdbc.sql("INSERT INTO cor (usuario_id, nome, hex, neutra) "
                            + "VALUES (:u, :nome, :hex, :neutra) RETURNING id")
                    .param("hex", r.hex()).param("neutra", Boolean.TRUE.equals(r.neutral()));
            case SLEEVE_LENGTH -> jdbc.sql("INSERT INTO comprimento_manga (usuario_id, nome, ordem) "
                            + "VALUES (:u, :nome, :ordem) RETURNING id")
                    .param("ordem", r.order());
            case PATTERN, FABRIC -> jdbc.sql("INSERT INTO " + type.table() + " (usuario_id, nome) "
                    + "VALUES (:u, :nome) RETURNING id");
        };
        return stmt.param("u", userId).param("nome", r.name().trim()).query(Long.class).single();
    }

    /** Returns how many rows changed (0 = does not exist for this user). */
    public int update(CatalogType type, Long userId, Long id, CatalogRequest r) {
        var stmt = switch (type) {
            case CATEGORY -> jdbc.sql("UPDATE categoria SET nome = :nome, slot_padrao = :slot, calcado_aberto = :aberto "
                            + "WHERE usuario_id = :u AND id = :id")
                    .param("slot", r.defaultSlot().name()).param("aberto", Boolean.TRUE.equals(r.openFootwear()));
            case COLOR -> jdbc.sql("UPDATE cor SET nome = :nome, hex = :hex, neutra = :neutra "
                            + "WHERE usuario_id = :u AND id = :id")
                    .param("hex", r.hex()).param("neutra", Boolean.TRUE.equals(r.neutral()));
            case SLEEVE_LENGTH -> jdbc.sql("UPDATE comprimento_manga SET nome = :nome, ordem = :ordem "
                            + "WHERE usuario_id = :u AND id = :id")
                    .param("ordem", r.order());
            case PATTERN, FABRIC -> jdbc.sql("UPDATE " + type.table() + " SET nome = :nome "
                    + "WHERE usuario_id = :u AND id = :id");
        };
        return stmt.param("u", userId).param("id", id).param("nome", r.name().trim()).update();
    }

    public int setActive(CatalogType type, Long userId, Long id, boolean active) {
        return jdbc.sql("UPDATE " + type.table() + " SET ativo = :a WHERE usuario_id = :u AND id = :id")
                .param("a", active).param("u", userId).param("id", id).update();
    }

    /** Exists for the user and (if requireActive) is active. */
    public boolean exists(CatalogType type, Long userId, Long id, boolean requireActive) {
        return jdbc.sql("SELECT count(*) FROM " + type.table() + " WHERE usuario_id = :u AND id = :id"
                        + (requireActive ? " AND ativo" : ""))
                .param("u", userId).param("id", id).query(Long.class).single() > 0;
    }

    private static CatalogResponse mapRow(CatalogType type, ResultSet rs) throws SQLException {
        Long id = rs.getLong("id");
        String name = rs.getString("nome");
        boolean active = rs.getBoolean("ativo");
        return switch (type) {
            case CATEGORY -> new CatalogResponse(id, name, active,
                    Slot.valueOf(rs.getString("slot_padrao")), null, null, null, rs.getBoolean("calcado_aberto"));
            case COLOR -> new CatalogResponse(id, name, active, null, rs.getString("hex"), rs.getBoolean("neutra"), null, null);
            case SLEEVE_LENGTH -> new CatalogResponse(id, name, active, null, null, null, rs.getInt("ordem"), null);
            case PATTERN, FABRIC -> new CatalogResponse(id, name, active, null, null, null, null, null);
        };
    }

    /** How many pieces use the value. Zero = it can be deleted. */
    public long countPiecesUsing(CatalogType type, Long userId, Long id) {
        String condition = switch (type) {
            case CATEGORY -> "categoria_id = :id";
            case COLOR -> "(cor_primaria_id = :id OR cor_secundaria_id = :id)";
            case PATTERN -> "estampa_id = :id";
            case FABRIC -> "(tecido_id = :id OR tecido_secundario_id = :id)";
            case SLEEVE_LENGTH -> "comprimento_manga_id = :id";
        };
        return jdbc.sql("SELECT count(*) FROM peca WHERE usuario_id = :u AND " + condition)
                .param("u", userId).param("id", id).query(Long.class).single();
    }

    /** Deletes the value and whatever only exists because of it (occasion bans, color tastes). */
    public int remove(CatalogType type, Long userId, Long id) {
        if (type == CatalogType.CATEGORY) {
            jdbc.sql("DELETE FROM ocasiao_categoria_proibida WHERE categoria_id = :id").param("id", id).update();
        }
        if (type == CatalogType.COLOR) {
            jdbc.sql("DELETE FROM preferencia_cor WHERE usuario_id = :u AND (cor_a_id = :id OR cor_b_id = :id)")
                    .param("u", userId).param("id", id).update();
            jdbc.sql("DELETE FROM afinidade_cor WHERE usuario_id = :u AND (cor_a_id = :id OR cor_b_id = :id)")
                    .param("u", userId).param("id", id).update();
        }
        return jdbc.sql("DELETE FROM " + type.table() + " WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).update();
    }
}
