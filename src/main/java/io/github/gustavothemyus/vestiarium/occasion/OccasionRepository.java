package io.github.gustavothemyus.vestiarium.occasion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OccasionRepository {

    private final JdbcClient jdbc;

    public OccasionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<OccasionResponse> list(Long userId, boolean includeInactive) {
        Map<Long, List<Long>> banned = new HashMap<>();
        jdbc.sql("SELECT p.ocasiao_id, p.categoria_id FROM ocasiao_categoria_proibida p "
                        + "JOIN ocasiao o ON o.id = p.ocasiao_id WHERE o.usuario_id = :u ORDER BY p.categoria_id")
                .param("u", userId)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2))).list()
                .forEach(e -> banned.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
        return jdbc.sql("SELECT * FROM ocasiao WHERE usuario_id = :u" + (includeInactive ? "" : " AND ativo")
                        + " ORDER BY lower(nome)")
                .param("u", userId)
                .query((rs, i) -> new OccasionResponse(rs.getLong("id"), rs.getString("nome"),
                        rs.getInt("formalidade_minima"), rs.getBoolean("exige_calcado_fechado"),
                        ThermalEnvironment.valueOf(rs.getString("ambiente_termico")), rs.getBoolean("ativo"), banned.getOrDefault(rs.getLong("id"), List.of())))
                .list();
    }

    private static ThermalEnvironment environment(OccasionRequest r) {
        return r.thermalEnvironment() == null ? ThermalEnvironment.NEUTRO : r.thermalEnvironment();
    }

    public Optional<OccasionResponse> find(Long userId, Long id) {
        return list(userId, true).stream().filter(o -> o.id().equals(id)).findFirst();
    }

    public Long insert(Long userId, OccasionRequest r) {
        return jdbc.sql("INSERT INTO ocasiao (usuario_id, nome, formalidade_minima, exige_calcado_fechado, ambiente_termico) "
                        + "VALUES (:u, :nome, :f, :c, :t) RETURNING id")
                .param("u", userId).param("nome", r.name().trim()).param("f", r.minimumFormality())
                .param("c", Boolean.TRUE.equals(r.requiresClosedFootwear()))
                .param("t", environment(r).name())
                .query(Long.class).single();
    }

    public int update(Long userId, Long id, OccasionRequest r) {
        return jdbc.sql("UPDATE ocasiao SET nome = :nome, formalidade_minima = :f, exige_calcado_fechado = :c, "
                        + "ambiente_termico = :t WHERE usuario_id = :u AND id = :id")
                .param("nome", r.name().trim()).param("f", r.minimumFormality())
                .param("c", Boolean.TRUE.equals(r.requiresClosedFootwear()))
                .param("t", environment(r).name())
                .param("u", userId).param("id", id).update();
    }

    public int setActive(Long userId, Long id, boolean active) {
        return jdbc.sql("UPDATE ocasiao SET ativo = :a WHERE usuario_id = :u AND id = :id")
                .param("a", active).param("u", userId).param("id", id).update();
    }

    public long countLooks(Long occasionId) {
        return jdbc.sql("SELECT count(*) FROM look_ocasiao WHERE ocasiao_id = :o").param("o", occasionId)
                .query(Long.class).single();
    }

    public long countScheduledDays(Long occasionId) {
        return jdbc.sql("SELECT count(*) FROM agenda_ocasiao WHERE ocasiao_id = :o").param("o", occasionId)
                .query(Long.class).single();
    }

    public int remove(Long userId, Long id) {
        jdbc.sql("DELETE FROM ocasiao_categoria_proibida WHERE ocasiao_id = :o").param("o", id).update();
        return jdbc.sql("DELETE FROM ocasiao WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).update();
    }

    /** Call only after confirming that the occasion belongs to the user. */
    public void replaceBanned(Long occasionId, List<Long> categoryIds) {
        jdbc.sql("DELETE FROM ocasiao_categoria_proibida WHERE ocasiao_id = :o").param("o", occasionId).update();
        for (Long c : categoryIds) {
            jdbc.sql("INSERT INTO ocasiao_categoria_proibida (ocasiao_id, categoria_id) VALUES (:o, :c)")
                    .param("o", occasionId).param("c", c).update();
        }
    }
}
