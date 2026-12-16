package io.github.gustavothemyus.vestiarium.ocasiao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OcasiaoRepository {

    private final JdbcClient jdbc;

    public OcasiaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<OcasiaoResposta> listar(Long usuarioId, boolean incluirInativas) {
        Map<Long, List<Long>> proibidas = new HashMap<>();
        jdbc.sql("SELECT p.ocasiao_id, p.categoria_id FROM ocasiao_categoria_proibida p "
                        + "JOIN ocasiao o ON o.id = p.ocasiao_id WHERE o.usuario_id = :u ORDER BY p.categoria_id")
                .param("u", usuarioId)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2))).list()
                .forEach(e -> proibidas.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
        return jdbc.sql("SELECT * FROM ocasiao WHERE usuario_id = :u" + (incluirInativas ? "" : " AND ativo")
                        + " ORDER BY lower(nome)")
                .param("u", usuarioId)
                .query((rs, i) -> new OcasiaoResposta(rs.getLong("id"), rs.getString("nome"),
                        rs.getInt("formalidade_minima"), rs.getBoolean("exige_calcado_fechado"),
                        AmbienteTermico.valueOf(rs.getString("ambiente_termico")), rs.getBoolean("ativo"), proibidas.getOrDefault(rs.getLong("id"), List.of())))
                .list();
    }

    private static AmbienteTermico ambiente(OcasiaoRequest r) {
        return r.ambienteTermico() == null ? AmbienteTermico.NEUTRO : r.ambienteTermico();
    }

    public Optional<OcasiaoResposta> buscar(Long usuarioId, Long id) {
        return listar(usuarioId, true).stream().filter(o -> o.id().equals(id)).findFirst();
    }

    public Long inserir(Long usuarioId, OcasiaoRequest r) {
        return jdbc.sql("INSERT INTO ocasiao (usuario_id, nome, formalidade_minima, exige_calcado_fechado, ambiente_termico) "
                        + "VALUES (:u, :nome, :f, :c, :t) RETURNING id")
                .param("u", usuarioId).param("nome", r.nome().trim()).param("f", r.formalidadeMinima())
                .param("c", Boolean.TRUE.equals(r.exigeCalcadoFechado()))
                .param("t", ambiente(r).name())
                .query(Long.class).single();
    }

    public int atualizar(Long usuarioId, Long id, OcasiaoRequest r) {
        return jdbc.sql("UPDATE ocasiao SET nome = :nome, formalidade_minima = :f, exige_calcado_fechado = :c, "
                        + "ambiente_termico = :t WHERE usuario_id = :u AND id = :id")
                .param("nome", r.nome().trim()).param("f", r.formalidadeMinima())
                .param("c", Boolean.TRUE.equals(r.exigeCalcadoFechado()))
                .param("t", ambiente(r).name())
                .param("u", usuarioId).param("id", id).update();
    }

    public int definirAtivo(Long usuarioId, Long id, boolean ativo) {
        return jdbc.sql("UPDATE ocasiao SET ativo = :a WHERE usuario_id = :u AND id = :id")
                .param("a", ativo).param("u", usuarioId).param("id", id).update();
    }

    public long contarLooks(Long ocasiaoId) {
        return jdbc.sql("SELECT count(*) FROM look_ocasiao WHERE ocasiao_id = :o").param("o", ocasiaoId)
                .query(Long.class).single();
    }

    public long contarDiasNaAgenda(Long ocasiaoId) {
        return jdbc.sql("SELECT count(*) FROM agenda_ocasiao WHERE ocasiao_id = :o").param("o", ocasiaoId)
                .query(Long.class).single();
    }

    public int excluir(Long usuarioId, Long id) {
        jdbc.sql("DELETE FROM ocasiao_categoria_proibida WHERE ocasiao_id = :o").param("o", id).update();
        return jdbc.sql("DELETE FROM ocasiao WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id).update();
    }

    /** Chamar so depois de confirmar que a ocasiao e do usuario. */
    public void substituirProibidas(Long ocasiaoId, List<Long> categoriaIds) {
        jdbc.sql("DELETE FROM ocasiao_categoria_proibida WHERE ocasiao_id = :o").param("o", ocasiaoId).update();
        for (Long c : categoriaIds) {
            jdbc.sql("INSERT INTO ocasiao_categoria_proibida (ocasiao_id, categoria_id) VALUES (:o, :c)")
                    .param("o", ocasiaoId).param("c", c).update();
        }
    }
}
