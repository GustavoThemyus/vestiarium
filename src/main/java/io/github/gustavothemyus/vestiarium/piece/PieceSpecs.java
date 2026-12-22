package io.github.gustavothemyus.vestiarium.piece;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Dynamic listing filter (RF-14), built at runtime with the Criteria API. */
final class PieceSpecs {

    private PieceSpecs() {
    }

    /**
     * @param searchTags ids of the user's tags whose name contains the search text (RF-17); the search matches
     * the piece name OR any of those tags
     */
    static Specification<Piece> from(Long userId, PieceFilter f, Collection<Long> searchTags) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("userId"), userId)); // RNF-06: always filtered by owner

            if (f.category() != null) ps.add(cb.equal(root.get("categoryId"), f.category()));
            if (f.slot() != null) ps.add(cb.equal(root.get("slot"), f.slot()));
            if (f.formalityMin() != null) ps.add(cb.greaterThanOrEqualTo(root.get("formality"), f.formalityMin()));
            if (f.formalityMax() != null) ps.add(cb.lessThanOrEqualTo(root.get("formality"), f.formalityMax()));
            if (f.thermalBand() != null) ps.add(cb.equal(root.get("thermalBand"), f.thermalBand()));
            if (f.primaryColor() != null) ps.add(cb.equal(root.get("primaryColorId"), f.primaryColor()));
            if (f.pattern() != null) ps.add(cb.equal(root.get("patternId"), f.pattern()));
            if (f.fabric() != null) {
                ps.add(cb.or(cb.equal(root.get("fabricId"), f.fabric()),
                        cb.equal(root.get("secondaryFabricId"), f.fabric())));
            }
            if (f.sleeveLength() != null) ps.add(cb.equal(root.get("sleeveLengthId"), f.sleeveLength()));
            if (f.available() != null) ps.add(cb.equal(root.get("available"), f.available()));

            if (f.tags() != null) {
                for (Long tagId : f.tags()) {
                    ps.add(cb.isMember(tagId, root.<Collection<Long>>get("tagIds")));
                }
            }

            if (f.search() != null && !f.search().isBlank()) {
                List<Predicate> ors = new ArrayList<>();
                String snippet = "%" + escape(f.search().trim().toLowerCase()) + "%";
                ors.add(cb.like(cb.lower(root.get("name")), snippet, '\\'));
                for (Long tagId : searchTags) {
                    ors.add(cb.isMember(tagId, root.<Collection<Long>>get("tagIds")));
                }
                ps.add(cb.or(ors.toArray(new Predicate[0])));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
