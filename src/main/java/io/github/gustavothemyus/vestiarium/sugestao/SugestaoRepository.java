package io.github.gustavothemyus.vestiarium.sugestao;

import io.github.gustavothemyus.vestiarium.peca.Slot;
import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.sql.Date;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Leituras que o motor precisa, todas filtradas por usuário (RNF-06). */
@Repository
public class SugestaoRepository {

    /** Peça com os nomes de catálogo já resolvidos, antes de virar {@link Candidata}. */
    public record PecaLinha(Long id, String nome, Slot slot, Long categoriaId, String categoria, Long corPrimariaId,
                            Long corSecundariaId, Integer formalidade, Integer faixaTermica, String estampa,
                            boolean vesteSozinha, boolean calcadoAberto, java.time.LocalDate ultimoUso, int vezesUsada,
                            String fotoUrl) {
    }

    private final JdbcClient jdbc;

    public SugestaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<PecaLinha> pecasDisponiveis(Long usuarioId) {
        return jdbc.sql("SELECT p.id, p.nome, p.slot, p.categoria_id, c.nome AS categoria, p.cor_primaria_id, "
                        + "p.cor_secundaria_id, p.formalidade, p.faixa_termica, e.nome AS estampa, p.veste_sozinha, "
                        + "c.calcado_aberto, p.ultimo_uso, p.vezes_usada, p.foto_url "
                        + "FROM peca p LEFT JOIN categoria c ON c.id = p.categoria_id "
                        + "LEFT JOIN estampa e ON e.id = p.estampa_id "
                        + "WHERE p.usuario_id = :u AND p.disponivel")
                .param("u", usuarioId)
                .query((rs, i) -> {
                    Date uso = rs.getDate("ultimo_uso");
                    return new PecaLinha(rs.getLong("id"), rs.getString("nome"), Slot.valueOf(rs.getString("slot")),
                            (Long) rs.getObject("categoria_id"), rs.getString("categoria"),
                            (Long) rs.getObject("cor_primaria_id"), (Long) rs.getObject("cor_secundaria_id"),
                            (Integer) rs.getObject("formalidade"), (Integer) rs.getObject("faixa_termica"),
                            rs.getString("estampa"), rs.getBoolean("veste_sozinha"), rs.getBoolean("calcado_aberto"),
                            uso == null ? null : uso.toLocalDate(), rs.getInt("vezes_usada"), rs.getString("foto_url"));
                }).list();
    }

    /** id -> disponível, só das peças do usuário: o que não vier aqui não existe para ele. */
    public Map<Long, Boolean> disponibilidadeDe(Long usuarioId, Collection<Long> ids) {
        Map<Long, Boolean> r = new HashMap<>();
        if (ids.isEmpty()) {
            return r;
        }
        jdbc.sql("SELECT id, disponivel FROM peca WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", usuarioId).param("ids", ids)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getBoolean(2))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    public Map<Long, String> nomesDeCor(Long usuarioId) {
        Map<Long, String> r = new HashMap<>();
        jdbc.sql("SELECT id, nome FROM cor WHERE usuario_id = :u").param("u", usuarioId)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getString(2))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    /** Pares que o app aprendeu pelo uso (origem APRENDIDA). */
    public java.util.Set<Gosto.Par> preferenciasAprendidas(Long usuarioId) {
        return new java.util.HashSet<>(jdbc.sql("SELECT cor_a_id, cor_b_id FROM preferencia_cor "
                        + "WHERE usuario_id = :u AND origem = 'APRENDIDA'")
                .param("u", usuarioId).query((rs, i) -> Gosto.Par.de(rs.getLong(1), rs.getLong(2))).list());
    }

    /** Contagem do aprendizado por par de cores (RN-22). */
    public Map<Gosto.Par, Integer> afinidades(Long usuarioId) {
        Map<Gosto.Par, Integer> r = new HashMap<>();
        jdbc.sql("SELECT cor_a_id, cor_b_id, peso FROM afinidade_cor WHERE usuario_id = :u AND peso <> 0")
                .param("u", usuarioId)
                .query((rs, i) -> Map.entry(Gosto.Par.de(rs.getLong(1), rs.getLong(2)), rs.getInt(3))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    public Map<Gosto.Par, Veredito> preferenciasDeCor(Long usuarioId) {
        Map<Gosto.Par, Veredito> r = new HashMap<>();
        jdbc.sql("SELECT cor_a_id, cor_b_id, veredito FROM preferencia_cor WHERE usuario_id = :u")
                .param("u", usuarioId)
                .query((rs, i) -> Map.entry(Gosto.Par.de(rs.getLong(1), rs.getLong(2)),
                        Veredito.valueOf(rs.getString(3)))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }
}
