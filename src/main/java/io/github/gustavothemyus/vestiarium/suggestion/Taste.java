package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.Map;
import java.util.Set;

/** Preferência dela em dois níveis (RN-21): par de cores vale para o guarda-roupa todo, par de peças só para as duas. */
public record Taste(Map<Pair, Verdict> colors, Map<Pair, Verdict> pieces, Map<Long, String> colorNames,
                    Set<Pair> learnedOnes, Map<Pair, Integer> weights) {

    /** Sem aprendizado: só o que ela marcou. */
    public Taste(Map<Pair, Verdict> colors, Map<Pair, Verdict> pieces, Map<Long, String> colorNames) {
        this(colors, pieces, colorNames, Set.of(), Map.of());
    }

    /** Par sem ordem: (A,B) e (B,A) são o mesmo. */
    public record Pair(long a, long b) {
        public static Pair from(long x, long y) {
            return new Pair(Math.min(x, y), Math.max(x, y));
        }
    }

    public static Taste empty() {
        return new Taste(Map.of(), Map.of(), Map.of());
    }

    String colorNameOf(Long id) {
        return colorNames.getOrDefault(id, "cor");
    }
}
