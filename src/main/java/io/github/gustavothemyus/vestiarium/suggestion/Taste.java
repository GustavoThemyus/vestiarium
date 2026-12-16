package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.Map;
import java.util.Set;

/**
 * The user's preference at two levels (RN-21): a color pair applies to the whole wardrobe, a piece pair only to
 * those two.
 */
public record Taste(Map<Pair, Verdict> colors, Map<Pair, Verdict> pieces, Map<Long, String> colorNames,
                    Set<Pair> learnedOnes, Map<Pair, Integer> weights) {

    /** No learning: only what the user marked. */
    public Taste(Map<Pair, Verdict> colors, Map<Pair, Verdict> pieces, Map<Long, String> colorNames) {
        this(colors, pieces, colorNames, Set.of(), Map.of());
    }

    /** Unordered pair: (A,B) and (B,A) are the same. */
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
