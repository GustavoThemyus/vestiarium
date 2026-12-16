package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.Set;

/** RF-24: fixar peças, excluir categorias, exigir terceira peça e completar com acessórios. */
public record Constraints(Set<Long> pinnedPiecesList, Set<Long> excludedCategories, boolean requireLayer,
                         boolean includeAccessories) {

    /** Sem acessórios sugeridos: só entram os que ela fixou. */
    public Constraints(Set<Long> pinnedPiecesList, Set<Long> excludedCategories, boolean requireLayer) {
        this(pinnedPiecesList, excludedCategories, requireLayer, false);
    }

    public static Constraints none() {
        return new Constraints(Set.of(), Set.of(), false, false);
    }
}
