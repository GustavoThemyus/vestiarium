package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import java.util.List;

public record SuggestionResponse(List<ProposedLook> looks, List<String> notices, String weather) {

    /**
     * Thermal bands with and without the third piece (RN-13); the one with it is null when the look has none.
     */
    public record ProposedLook(List<PieceSummary> items, int score, List<String> reasons, List<String> warnings,
                               Integer formality, Integer bandWithoutLayer, Integer bandWithLayer,
                               boolean withLayer) {
    }
}
