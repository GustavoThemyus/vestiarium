package io.github.gustavothemyus.vestiarium.preference;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Preference between two colors (RN-21). The pair is stored with the lower id first. Everything filtered by
 * user.
 */
@Repository
public class ColorPreferenceRepository {

    public record Row(Long id, Long colorAId, Long colorBId, Verdict verdict, int weight, PreferenceOrigin origin) {
    }

    public record Observation(Long colorAId, Long colorBId, int weight) {
    }

    private final JdbcClient jdbc;

    public ColorPreferenceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Stores the pair with the lower id first, so (A,B) and (B,A) are not duplicated. */
    public void insert(Long userId, Long colorX, Long colorY, Verdict verdict, int weight, PreferenceOrigin origin) {
        long a = Math.min(colorX, colorY);
        long b = Math.max(colorX, colorY);
        jdbc.sql("INSERT INTO preferencia_cor (usuario_id, cor_a_id, cor_b_id, veredito, peso, origem) "
                        + "VALUES (:u, :a, :b, :v, :p, :o)")
                .param("u", userId).param("a", a).param("b", b)
                .param("v", verdict.name()).param("p", weight).param("o", origin.name())
                .update();
    }

    public List<Row> list(Long userId) {
        return jdbc.sql("SELECT id, cor_a_id, cor_b_id, veredito, peso, origem FROM preferencia_cor "
                        + "WHERE usuario_id = :u ORDER BY origem, id")
                .param("u", userId).query(ColorPreferenceRepository::row).list();
    }

    public Optional<Row> find(Long userId, Long id) {
        return jdbc.sql("SELECT id, cor_a_id, cor_b_id, veredito, peso, origem FROM preferencia_cor "
                        + "WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).query(ColorPreferenceRepository::row).optional();
    }

    public Optional<Row> findByPair(Long userId, Long colorX, Long colorY) {
        return jdbc.sql("SELECT id, cor_a_id, cor_b_id, veredito, peso, origem FROM preferencia_cor "
                        + "WHERE usuario_id = :u AND cor_a_id = :a AND cor_b_id = :b")
                .param("u", userId).param("a", Math.min(colorX, colorY)).param("b", Math.max(colorX, colorY))
                .query(ColorPreferenceRepository::row).optional();
    }

    /** Marked by the user (RF-32): creates or replaces whatever exists, including a learned one. */
    public Long saveManual(Long userId, Long colorX, Long colorY, Verdict verdict) {
        return jdbc.sql("INSERT INTO preferencia_cor (usuario_id, cor_a_id, cor_b_id, veredito, peso, origem) "
                        + "VALUES (:u, :a, :b, :v, 0, 'MANUAL') "
                        + "ON CONFLICT (usuario_id, cor_a_id, cor_b_id) DO UPDATE "
                        + "SET veredito = EXCLUDED.veredito, peso = 0, origem = 'MANUAL' RETURNING id")
                .param("u", userId).param("a", Math.min(colorX, colorY)).param("b", Math.max(colorX, colorY))
                .param("v", verdict.name()).query(Long.class).single();
    }

    public void updateWeight(Long userId, Long id, int weight) {
        jdbc.sql("UPDATE preferencia_cor SET peso = :p WHERE usuario_id = :u AND id = :id")
                .param("p", weight).param("u", userId).param("id", id).update();
    }

    public int removeItem(Long userId, Long id) {
        return jdbc.sql("DELETE FROM preferencia_cor WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).update();
    }

    // ---------- learning count (afinidade_cor) ----------

    /** Adds delta to the pair (never below the floor) and returns the new weight. */
    public int addAffinity(Long userId, Long colorX, Long colorY, int delta, int floor) {
        return jdbc.sql("INSERT INTO afinidade_cor (usuario_id, cor_a_id, cor_b_id, peso) "
                        + "VALUES (:u, :a, :b, GREATEST(:piso, :d)) "
                        + "ON CONFLICT (usuario_id, cor_a_id, cor_b_id) "
                        + "DO UPDATE SET peso = GREATEST(:piso, afinidade_cor.peso + :d) RETURNING peso")
                .param("u", userId).param("a", Math.min(colorX, colorY)).param("b", Math.max(colorX, colorY))
                .param("d", delta).param("piso", floor).query(Integer.class).single();
    }

    public void resetAffinity(Long userId, Long colorX, Long colorY) {
        jdbc.sql("DELETE FROM afinidade_cor WHERE usuario_id = :u AND cor_a_id = :a AND cor_b_id = :b")
                .param("u", userId).param("a", Math.min(colorX, colorY)).param("b", Math.max(colorX, colorY)).update();
    }

    /** Pairs with a non-zero count and no recorded preference: what the app is watching. */
    public List<Observation> observations(Long userId) {
        return jdbc.sql("SELECT f.cor_a_id, f.cor_b_id, f.peso FROM afinidade_cor f "
                        + "WHERE f.usuario_id = :u AND f.peso <> 0 AND NOT EXISTS (SELECT 1 FROM preferencia_cor p "
                        + "WHERE p.usuario_id = f.usuario_id AND p.cor_a_id = f.cor_a_id AND p.cor_b_id = f.cor_b_id) "
                        + "ORDER BY abs(f.peso) DESC, f.cor_a_id, f.cor_b_id")
                .param("u", userId)
                .query((rs, i) -> new Observation(rs.getLong(1), rs.getLong(2), rs.getInt(3))).list();
    }

    public Map<Long, List<Long>> pieceColors(Long userId, java.util.Collection<Long> pieceIds) {
        Map<Long, List<Long>> r = new HashMap<>();
        if (pieceIds.isEmpty()) {
            return r;
        }
        jdbc.sql("SELECT id, cor_primaria_id, cor_secundaria_id FROM peca WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", userId).param("ids", pieceIds)
                .query((rs, i) -> {
                    List<Long> colors = new java.util.ArrayList<>(2);
                    for (String c : new String[]{"cor_primaria_id", "cor_secundaria_id"}) {
                        Object v = rs.getObject(c);
                        if (v != null) {
                            colors.add(((Number) v).longValue());
                        }
                    }
                    return Map.entry(rs.getLong("id"), colors);
                }).list().forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    private static Row row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new Row(rs.getLong("id"), rs.getLong("cor_a_id"), rs.getLong("cor_b_id"),
                Verdict.valueOf(rs.getString("veredito")), rs.getInt("peso"),
                PreferenceOrigin.valueOf(rs.getString("origem")));
    }
}
