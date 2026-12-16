package io.github.gustavothemyus.vestiarium.catalogo;

import io.github.gustavothemyus.vestiarium.peca.Slot;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Acesso por JDBC aos cinco catalogos. Nome de tabela vem de {@link TipoCatalogo} (lista fechada),
 * valores vao sempre como parametro. Toda consulta filtra por usuario (RNF-06).
 */
@Repository
public class CatalogoRepository {

    private final JdbcClient jdbc;

    public CatalogoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<CatalogoResposta> listar(TipoCatalogo tipo, Long usuarioId, boolean incluirInativos) {
        String ordem = tipo == TipoCatalogo.COMPRIMENTO_MANGA ? "ordem, id" : "lower(nome)";
        String sql = "SELECT * FROM " + tipo.tabela() + " WHERE usuario_id = :u"
                + (incluirInativos ? "" : " AND ativo") + " ORDER BY " + ordem;
        return jdbc.sql(sql).param("u", usuarioId).query((rs, i) -> mapear(tipo, rs)).list();
    }

    public Optional<CatalogoResposta> buscar(TipoCatalogo tipo, Long usuarioId, Long id) {
        return jdbc.sql("SELECT * FROM " + tipo.tabela() + " WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id)
                .query((rs, i) -> mapear(tipo, rs)).optional();
    }

    public int proximaOrdemManga(Long usuarioId) {
        return jdbc.sql("SELECT COALESCE(MAX(ordem), 0) + 1 FROM comprimento_manga WHERE usuario_id = :u")
                .param("u", usuarioId).query(Integer.class).single();
    }

    public Long inserir(TipoCatalogo tipo, Long usuarioId, CatalogoRequest r) {
        var stmt = switch (tipo) {
            case CATEGORIA -> jdbc.sql("INSERT INTO categoria (usuario_id, nome, slot_padrao, calcado_aberto) "
                            + "VALUES (:u, :nome, :slot, :aberto) RETURNING id")
                    .param("slot", r.slotPadrao().name()).param("aberto", Boolean.TRUE.equals(r.calcadoAberto()));
            case COR -> jdbc.sql("INSERT INTO cor (usuario_id, nome, hex, neutra) "
                            + "VALUES (:u, :nome, :hex, :neutra) RETURNING id")
                    .param("hex", r.hex()).param("neutra", Boolean.TRUE.equals(r.neutra()));
            case COMPRIMENTO_MANGA -> jdbc.sql("INSERT INTO comprimento_manga (usuario_id, nome, ordem) "
                            + "VALUES (:u, :nome, :ordem) RETURNING id")
                    .param("ordem", r.ordem());
            case ESTAMPA, TECIDO -> jdbc.sql("INSERT INTO " + tipo.tabela() + " (usuario_id, nome) "
                    + "VALUES (:u, :nome) RETURNING id");
        };
        return stmt.param("u", usuarioId).param("nome", r.nome().trim()).query(Long.class).single();
    }

    /** Devolve quantas linhas mudaram (0 = nao existe para este usuario). */
    public int atualizar(TipoCatalogo tipo, Long usuarioId, Long id, CatalogoRequest r) {
        var stmt = switch (tipo) {
            case CATEGORIA -> jdbc.sql("UPDATE categoria SET nome = :nome, slot_padrao = :slot, calcado_aberto = :aberto "
                            + "WHERE usuario_id = :u AND id = :id")
                    .param("slot", r.slotPadrao().name()).param("aberto", Boolean.TRUE.equals(r.calcadoAberto()));
            case COR -> jdbc.sql("UPDATE cor SET nome = :nome, hex = :hex, neutra = :neutra "
                            + "WHERE usuario_id = :u AND id = :id")
                    .param("hex", r.hex()).param("neutra", Boolean.TRUE.equals(r.neutra()));
            case COMPRIMENTO_MANGA -> jdbc.sql("UPDATE comprimento_manga SET nome = :nome, ordem = :ordem "
                            + "WHERE usuario_id = :u AND id = :id")
                    .param("ordem", r.ordem());
            case ESTAMPA, TECIDO -> jdbc.sql("UPDATE " + tipo.tabela() + " SET nome = :nome "
                    + "WHERE usuario_id = :u AND id = :id");
        };
        return stmt.param("u", usuarioId).param("id", id).param("nome", r.nome().trim()).update();
    }

    public int definirAtivo(TipoCatalogo tipo, Long usuarioId, Long id, boolean ativo) {
        return jdbc.sql("UPDATE " + tipo.tabela() + " SET ativo = :a WHERE usuario_id = :u AND id = :id")
                .param("a", ativo).param("u", usuarioId).param("id", id).update();
    }

    /** Existe para o usuario e (se exigirAtivo) esta ativo. */
    public boolean existe(TipoCatalogo tipo, Long usuarioId, Long id, boolean exigirAtivo) {
        return jdbc.sql("SELECT count(*) FROM " + tipo.tabela() + " WHERE usuario_id = :u AND id = :id"
                        + (exigirAtivo ? " AND ativo" : ""))
                .param("u", usuarioId).param("id", id).query(Long.class).single() > 0;
    }

    private static CatalogoResposta mapear(TipoCatalogo tipo, ResultSet rs) throws SQLException {
        Long id = rs.getLong("id");
        String nome = rs.getString("nome");
        boolean ativo = rs.getBoolean("ativo");
        return switch (tipo) {
            case CATEGORIA -> new CatalogoResposta(id, nome, ativo,
                    Slot.valueOf(rs.getString("slot_padrao")), null, null, null, rs.getBoolean("calcado_aberto"));
            case COR -> new CatalogoResposta(id, nome, ativo, null, rs.getString("hex"), rs.getBoolean("neutra"), null, null);
            case COMPRIMENTO_MANGA -> new CatalogoResposta(id, nome, ativo, null, null, null, rs.getInt("ordem"), null);
            case ESTAMPA, TECIDO -> new CatalogoResposta(id, nome, ativo, null, null, null, null, null);
        };
    }

    /** Quantas pecas usam o valor. Zero = pode apagar. */
    public long contarPecasUsando(TipoCatalogo tipo, Long usuarioId, Long id) {
        String condicao = switch (tipo) {
            case CATEGORIA -> "categoria_id = :id";
            case COR -> "(cor_primaria_id = :id OR cor_secundaria_id = :id)";
            case ESTAMPA -> "estampa_id = :id";
            case TECIDO -> "tecido_id = :id";
            case COMPRIMENTO_MANGA -> "comprimento_manga_id = :id";
        };
        return jdbc.sql("SELECT count(*) FROM peca WHERE usuario_id = :u AND " + condicao)
                .param("u", usuarioId).param("id", id).query(Long.class).single();
    }

    /** Apaga o valor e o que so existe por causa dele (proibicoes de ocasiao, gostos de cor). */
    public int excluir(TipoCatalogo tipo, Long usuarioId, Long id) {
        if (tipo == TipoCatalogo.CATEGORIA) {
            jdbc.sql("DELETE FROM ocasiao_categoria_proibida WHERE categoria_id = :id").param("id", id).update();
        }
        if (tipo == TipoCatalogo.COR) {
            jdbc.sql("DELETE FROM preferencia_cor WHERE usuario_id = :u AND (cor_a_id = :id OR cor_b_id = :id)")
                    .param("u", usuarioId).param("id", id).update();
            jdbc.sql("DELETE FROM afinidade_cor WHERE usuario_id = :u AND (cor_a_id = :id OR cor_b_id = :id)")
                    .param("u", usuarioId).param("id", id).update();
        }
        return jdbc.sql("DELETE FROM " + tipo.tabela() + " WHERE usuario_id = :u AND id = :id")
                .param("u", usuarioId).param("id", id).update();
    }
}
