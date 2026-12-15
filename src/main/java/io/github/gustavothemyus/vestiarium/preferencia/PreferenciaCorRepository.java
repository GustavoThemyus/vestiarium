package io.github.gustavothemyus.vestiarium.preferencia;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Preferência entre duas cores (RN-21). Par gravado com o menor id primeiro. Tudo filtrado por usuário. */
@Repository
public class PreferenciaCorRepository {

    public record Linha(Long id, Long corAId, Long corBId, Veredito veredito, int peso, OrigemPreferencia origem) {
    }

    public record Observacao(Long corAId, Long corBId, int peso) {
    }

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

    public List<Linha> listar(Long usuarioId) {
        return jdbc.sql("SELECT id, cor_a_id, cor_b_id, veredito, peso, origem FROM preferencia_cor "
                        + "WHERE usuario_id = :u ORDER BY origem, id")
                .param("u", usuarioId).query(PreferenciaCorRepository::linha).list();
    }

    public Optional<Linha> buscar(Long usuarioId, Long id) {
        return jdbc.sql("SELECT id, cor_a_id, cor_b_id, veredito, peso, origem FROM preferencia_cor "
                        + "WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id).query(PreferenciaCorRepository::linha).optional();
    }

    public Optional<Linha> buscarPorPar(Long usuarioId, Long corX, Long corY) {
        return jdbc.sql("SELECT id, cor_a_id, cor_b_id, veredito, peso, origem FROM preferencia_cor "
                        + "WHERE usuario_id = :u AND cor_a_id = :a AND cor_b_id = :b")
                .param("u", usuarioId).param("a", Math.min(corX, corY)).param("b", Math.max(corX, corY))
                .query(PreferenciaCorRepository::linha).optional();
    }

    /** Marcada por ela (RF-32): cria ou troca o que existir, inclusive uma aprendida. */
    public Long gravarManual(Long usuarioId, Long corX, Long corY, Veredito veredito) {
        return jdbc.sql("INSERT INTO preferencia_cor (usuario_id, cor_a_id, cor_b_id, veredito, peso, origem) "
                        + "VALUES (:u, :a, :b, :v, 0, 'MANUAL') "
                        + "ON CONFLICT (usuario_id, cor_a_id, cor_b_id) DO UPDATE "
                        + "SET veredito = EXCLUDED.veredito, peso = 0, origem = 'MANUAL' RETURNING id")
                .param("u", usuarioId).param("a", Math.min(corX, corY)).param("b", Math.max(corX, corY))
                .param("v", veredito.name()).query(Long.class).single();
    }

    public void atualizarPeso(Long usuarioId, Long id, int peso) {
        jdbc.sql("UPDATE preferencia_cor SET peso = :p WHERE usuario_id = :u AND id = :id")
                .param("p", peso).param("u", usuarioId).param("id", id).update();
    }

    public int remover(Long usuarioId, Long id) {
        return jdbc.sql("DELETE FROM preferencia_cor WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id).update();
    }

    // ---------- contagem do aprendizado (afinidade_cor) ----------

    /** Soma delta ao par (nunca abaixo de piso) e devolve o peso novo. */
    public int somarAfinidade(Long usuarioId, Long corX, Long corY, int delta, int piso) {
        return jdbc.sql("INSERT INTO afinidade_cor (usuario_id, cor_a_id, cor_b_id, peso) "
                        + "VALUES (:u, :a, :b, GREATEST(:piso, :d)) "
                        + "ON CONFLICT (usuario_id, cor_a_id, cor_b_id) "
                        + "DO UPDATE SET peso = GREATEST(:piso, afinidade_cor.peso + :d) RETURNING peso")
                .param("u", usuarioId).param("a", Math.min(corX, corY)).param("b", Math.max(corX, corY))
                .param("d", delta).param("piso", piso).query(Integer.class).single();
    }

    public void zerarAfinidade(Long usuarioId, Long corX, Long corY) {
        jdbc.sql("DELETE FROM afinidade_cor WHERE usuario_id = :u AND cor_a_id = :a AND cor_b_id = :b")
                .param("u", usuarioId).param("a", Math.min(corX, corY)).param("b", Math.max(corX, corY)).update();
    }

    /** Pares com contagem diferente de zero e sem preferência registrada: o que o app está observando. */
    public List<Observacao> observacoes(Long usuarioId) {
        return jdbc.sql("SELECT f.cor_a_id, f.cor_b_id, f.peso FROM afinidade_cor f "
                        + "WHERE f.usuario_id = :u AND f.peso <> 0 AND NOT EXISTS (SELECT 1 FROM preferencia_cor p "
                        + "WHERE p.usuario_id = f.usuario_id AND p.cor_a_id = f.cor_a_id AND p.cor_b_id = f.cor_b_id) "
                        + "ORDER BY abs(f.peso) DESC, f.cor_a_id, f.cor_b_id")
                .param("u", usuarioId)
                .query((rs, i) -> new Observacao(rs.getLong(1), rs.getLong(2), rs.getInt(3))).list();
    }

    public Map<Long, List<Long>> coresDasPecas(Long usuarioId, java.util.Collection<Long> pecaIds) {
        Map<Long, List<Long>> r = new HashMap<>();
        if (pecaIds.isEmpty()) {
            return r;
        }
        jdbc.sql("SELECT id, cor_primaria_id, cor_secundaria_id FROM peca WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", usuarioId).param("ids", pecaIds)
                .query((rs, i) -> {
                    List<Long> cores = new java.util.ArrayList<>(2);
                    for (String c : new String[]{"cor_primaria_id", "cor_secundaria_id"}) {
                        Object v = rs.getObject(c);
                        if (v != null) {
                            cores.add(((Number) v).longValue());
                        }
                    }
                    return Map.entry(rs.getLong("id"), cores);
                }).list().forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    private static Linha linha(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new Linha(rs.getLong("id"), rs.getLong("cor_a_id"), rs.getLong("cor_b_id"),
                Veredito.valueOf(rs.getString("veredito")), rs.getInt("peso"),
                OrigemPreferencia.valueOf(rs.getString("origem")));
    }
}
