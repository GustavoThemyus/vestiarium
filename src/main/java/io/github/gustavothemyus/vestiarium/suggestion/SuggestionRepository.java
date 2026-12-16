package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.sql.Date;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Leituras que o motor precisa, todas filtradas por usuário (RNF-06). */
@Repository
public class SuggestionRepository {

    /** Peça com os nomes de catálogo já resolvidos, antes de virar {@link Candidata}. */
    public record PieceRow(Long id, String name, Slot slot, Long categoryId, String category, Long primaryColorId,
                            Long secondaryColorId, Integer formality, Integer thermalBand, String pattern,
                            boolean wornAlone, boolean openFootwear, java.time.LocalDate lastUse, int timesUsed,
                            String photoUrl) {
    }

    private final JdbcClient jdbc;

    public SuggestionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<PieceRow> availablePieces(Long userId) {
        return jdbc.sql("SELECT p.id, p.nome, p.slot, p.categoria_id, c.nome AS categoria, p.cor_primaria_id, "
                        + "p.cor_secundaria_id, p.formalidade, p.faixa_termica, e.nome AS estampa, p.veste_sozinha, "
                        + "c.calcado_aberto, p.ultimo_uso, p.vezes_usada, p.foto_url "
                        + "FROM peca p LEFT JOIN categoria c ON c.id = p.categoria_id "
                        + "LEFT JOIN estampa e ON e.id = p.estampa_id "
                        + "WHERE p.usuario_id = :u AND p.disponivel")
                .param("u", userId)
                .query((rs, i) -> {
                    Date usage = rs.getDate("ultimo_uso");
                    return new PieceRow(rs.getLong("id"), rs.getString("nome"), Slot.valueOf(rs.getString("slot")),
                            (Long) rs.getObject("categoria_id"), rs.getString("categoria"),
                            (Long) rs.getObject("cor_primaria_id"), (Long) rs.getObject("cor_secundaria_id"),
                            (Integer) rs.getObject("formalidade"), (Integer) rs.getObject("faixa_termica"),
                            rs.getString("estampa"), rs.getBoolean("veste_sozinha"), rs.getBoolean("calcado_aberto"),
                            usage == null ? null : usage.toLocalDate(), rs.getInt("vezes_usada"), rs.getString("foto_url"));
                }).list();
    }

    /** id -> disponível, só das peças do usuário: o que não vier aqui não existe para ele. */
    public Map<Long, Boolean> availabilityOf(Long userId, Collection<Long> ids) {
        Map<Long, Boolean> r = new HashMap<>();
        if (ids.isEmpty()) {
            return r;
        }
        jdbc.sql("SELECT id, disponivel FROM peca WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", userId).param("ids", ids)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getBoolean(2))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    public Map<Long, String> colorNames(Long userId) {
        Map<Long, String> r = new HashMap<>();
        jdbc.sql("SELECT id, nome FROM cor WHERE usuario_id = :u").param("u", userId)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getString(2))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    /** Pares que o app aprendeu pelo uso (origem APRENDIDA). */
    public java.util.Set<Taste.Pair> learnedPreferences(Long userId) {
        return new java.util.HashSet<>(jdbc.sql("SELECT cor_a_id, cor_b_id FROM preferencia_cor "
                        + "WHERE usuario_id = :u AND origem = 'APRENDIDA'")
                .param("u", userId).query((rs, i) -> Taste.Pair.from(rs.getLong(1), rs.getLong(2))).list());
    }

    /** Contagem do aprendizado por par de cores (RN-22). */
    public Map<Taste.Pair, Integer> affinities(Long userId) {
        Map<Taste.Pair, Integer> r = new HashMap<>();
        jdbc.sql("SELECT cor_a_id, cor_b_id, peso FROM afinidade_cor WHERE usuario_id = :u AND peso <> 0")
                .param("u", userId)
                .query((rs, i) -> Map.entry(Taste.Pair.from(rs.getLong(1), rs.getLong(2)), rs.getInt(3))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    public Map<Taste.Pair, Verdict> colorPreferences(Long userId) {
        Map<Taste.Pair, Verdict> r = new HashMap<>();
        jdbc.sql("SELECT cor_a_id, cor_b_id, veredito FROM preferencia_cor WHERE usuario_id = :u")
                .param("u", userId)
                .query((rs, i) -> Map.entry(Taste.Pair.from(rs.getLong(1), rs.getLong(2)),
                        Verdict.valueOf(rs.getString(3)))).list()
                .forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }
}
