package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import java.util.List;

public record SuggestionResponse(List<ProposedLook> looks, List<String> notices, String weather) {

    /** Faixas térmicas com e sem a terceira peça (RN-13); a com terceira vem nula quando o look não tem. */
    public record ProposedLook(List<PieceSummary> items, int score, List<String> reasons, List<String> warnings,
                               Integer formality, Integer bandWithoutLayer, Integer bandWithLayer,
                               boolean withLayer) {
    }
}
