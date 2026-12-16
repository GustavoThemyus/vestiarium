package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.List;

/** A proposed look, with the reason for each point (RN-23) and the warnings that do not eliminate it. */
public record SuggestedLook(List<Candidate> items, int score, List<String> reasons, List<String> warnings,
                           Integer formality, Integer bandWithoutLayer, Integer bandWithLayer,
                           boolean withLayer) {
}
