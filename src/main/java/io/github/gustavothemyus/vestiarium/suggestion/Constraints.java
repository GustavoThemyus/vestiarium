package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.Set;

/** RF-24: pin pieces, exclude categories, require a third piece and complete with accessories. */
public record Constraints(Set<Long> pinnedPiecesList, Set<Long> excludedCategories, boolean requireLayer,
                         boolean includeAccessories) {

    /** No suggested accessories: only the pinned ones go in. */
    public Constraints(Set<Long> pinnedPiecesList, Set<Long> excludedCategories, boolean requireLayer) {
        this(pinnedPiecesList, excludedCategories, requireLayer, false);
    }

    public static Constraints none() {
        return new Constraints(Set.of(), Set.of(), false, false);
    }
}
