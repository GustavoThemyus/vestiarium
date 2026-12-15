package io.github.gustavothemyus.vestiarium.peca;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Filtro dinamico da listagem (RF-14), montado em tempo de execucao pela Criteria API. */
final class PecaSpecs {

    private PecaSpecs() {
    }

    /**
     * @param etiquetasDaBusca ids das etiquetas da usuaria cujo nome contem o texto da busca (RF-17);
     *                         a busca casa no nome da peca OU em alguma dessas etiquetas
     */
    static Specification<Peca> de(Long usuarioId, PecaFiltro f, Collection<Long> etiquetasDaBusca) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("usuarioId"), usuarioId)); // RNF-06: sempre filtra pelo dono

            if (f.categoria() != null) ps.add(cb.equal(root.get("categoriaId"), f.categoria()));
            if (f.slot() != null) ps.add(cb.equal(root.get("slot"), f.slot()));
            if (f.formalidadeMin() != null) ps.add(cb.greaterThanOrEqualTo(root.get("formalidade"), f.formalidadeMin()));
            if (f.formalidadeMax() != null) ps.add(cb.lessThanOrEqualTo(root.get("formalidade"), f.formalidadeMax()));
            if (f.faixaTermica() != null) ps.add(cb.equal(root.get("faixaTermica"), f.faixaTermica()));
            if (f.corPrimaria() != null) ps.add(cb.equal(root.get("corPrimariaId"), f.corPrimaria()));
            if (f.estampa() != null) ps.add(cb.equal(root.get("estampaId"), f.estampa()));
            if (f.tecido() != null) ps.add(cb.equal(root.get("tecidoId"), f.tecido()));
            if (f.comprimentoManga() != null) ps.add(cb.equal(root.get("comprimentoMangaId"), f.comprimentoManga()));
            if (f.disponivel() != null) ps.add(cb.equal(root.get("disponivel"), f.disponivel()));

            if (f.etiquetas() != null) {
                for (Long etiquetaId : f.etiquetas()) {
                    ps.add(cb.isMember(etiquetaId, root.<Collection<Long>>get("etiquetaIds")));
                }
            }

            if (f.busca() != null && !f.busca().isBlank()) {
                List<Predicate> ou = new ArrayList<>();
                String trecho = "%" + escapar(f.busca().trim().toLowerCase()) + "%";
                ou.add(cb.like(cb.lower(root.get("nome")), trecho, '\\'));
                for (Long etiquetaId : etiquetasDaBusca) {
                    ou.add(cb.isMember(etiquetaId, root.<Collection<Long>>get("etiquetaIds")));
                }
                ps.add(cb.or(ou.toArray(new Predicate[0])));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    private static String escapar(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
