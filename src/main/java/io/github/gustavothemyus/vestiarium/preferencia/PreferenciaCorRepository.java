package io.github.gustavothemyus.vestiarium.preferencia;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PreferenciaCorRepository {

    private final JdbcClient jdbc;

    public PreferenciaCorRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Grava o par com o menor id primeiro, para nao duplicar (A,B) e (B,A). */
    public void inserir(Long usuarioId, Long corX, Long corY, Veredito veredito, int peso, OrigemPreferencia origem) {
        long a = Math.min(corX, corY);
        long b = Math.max(corX, corY);
        jdbc.sql("INSERT INTO preferencia_cor (usuario_id, cor_a_id, cor_b_id, veredito, peso, origem) "
                        + "VALUES (:u, :a, :b, :v, :p, :o)")
                .param("u", usuarioId).param("a", a).param("b", b)
                .param("v", veredito.name()).param("p", peso).param("o", origem.name())
                .update();
    }
}
