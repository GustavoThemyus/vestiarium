package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.List;

/** Um look proposto, com a explicação de cada ponto (RN-23) e os alertas que não o eliminam. */
public record SuggestedLook(List<Candidate> items, int score, List<String> reasons, List<String> warnings,
                           Integer formality, Integer bandWithoutLayer, Integer bandWithLayer,
                           boolean withLayer) {
}
