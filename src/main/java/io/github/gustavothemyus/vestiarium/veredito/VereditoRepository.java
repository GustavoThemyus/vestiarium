package io.github.gustavothemyus.vestiarium.veredito;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class VereditoRepository {

    public record Linha(Long id, Long pecaAId, Long pecaBId, Veredito veredito) {
    }

    private final JdbcClient jdbc;

    public VereditoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** O par e gravado com o menor id primeiro; registrar de novo troca o veredito (RF-21). */
    public Long gravar(Long usuarioId, Long menor, Long maior, Veredito v) {
        return jdbc.sql("INSERT INTO veredito_par (usuario_id, peca_a_id, peca_b_id, veredito) VALUES (:u, :a, :b, :v) "
                        + "ON CONFLICT (usuario_id, peca_a_id, peca_b_id) DO UPDATE SET veredito = EXCLUDED.veredito "
                        + "RETURNING id")
                .param("u", usuarioId).param("a", menor).param("b", maior).param("v", v.name())
                .query(Long.class).single();
    }

    public List<Linha> listar(Long usuarioId, Long pecaId) {
        return jdbc.sql("SELECT id, peca_a_id, peca_b_id, veredito FROM veredito_par WHERE usuario_id = :u"
                        + (pecaId != null ? " AND (peca_a_id = :p OR peca_b_id = :p)" : "") + " ORDER BY id DESC")
                .params(pecaId != null ? java.util.Map.of("u", usuarioId, "p", pecaId) : java.util.Map.of("u", usuarioId))
                .query((rs, i) -> new Linha(rs.getLong(1), rs.getLong(2), rs.getLong(3),
                        Veredito.valueOf(rs.getString(4)))).list();
    }

    public int remover(Long usuarioId, Long id) {
        return jdbc.sql("DELETE FROM veredito_par WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id).update();
    }
}
