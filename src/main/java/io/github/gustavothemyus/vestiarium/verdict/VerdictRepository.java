package io.github.gustavothemyus.vestiarium.verdict;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class VerdictRepository {

    public record Row(Long id, Long pieceAId, Long pieceBId, Verdict verdict) {
    }

    private final JdbcClient jdbc;

    public VerdictRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The pair is stored with the lower id first; registering again replaces the verdict (RF-21). */
    public Long save(Long userId, Long lesser, Long greater, Verdict v) {
        return jdbc.sql("INSERT INTO veredito_par (usuario_id, peca_a_id, peca_b_id, veredito) VALUES (:u, :a, :b, :v) "
                        + "ON CONFLICT (usuario_id, peca_a_id, peca_b_id) DO UPDATE SET veredito = EXCLUDED.veredito "
                        + "RETURNING id")
                .param("u", userId).param("a", lesser).param("b", greater).param("v", v.name())
                .query(Long.class).single();
    }

    public List<Row> list(Long userId, Long pieceId) {
        return jdbc.sql("SELECT id, peca_a_id, peca_b_id, veredito FROM veredito_par WHERE usuario_id = :u"
                        + (pieceId != null ? " AND (peca_a_id = :p OR peca_b_id = :p)" : "") + " ORDER BY id DESC")
                .params(pieceId != null ? java.util.Map.of("u", userId, "p", pieceId) : java.util.Map.of("u", userId))
                .query((rs, i) -> new Row(rs.getLong(1), rs.getLong(2), rs.getLong(3),
                        Verdict.valueOf(rs.getString(4)))).list();
    }

    public int removeItem(Long userId, Long id) {
        return jdbc.sql("DELETE FROM veredito_par WHERE usuario_id = :u AND id = :id")
                .param("u", userId).param("id", id).update();
    }
}
