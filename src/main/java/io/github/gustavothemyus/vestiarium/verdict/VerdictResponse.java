package io.github.gustavothemyus.vestiarium.verdict;

import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.shared.Verdict;

public record VerdictResponse(Long id, PieceSummary pieceA, PieceSummary pieceB, Verdict verdict) {
}
