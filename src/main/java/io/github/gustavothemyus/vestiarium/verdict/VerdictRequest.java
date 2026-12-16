package io.github.gustavothemyus.vestiarium.verdict;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import jakarta.validation.constraints.NotNull;

public record VerdictRequest(
        @NotNull(message = "Informe a primeira peça") Long pieceAId,
        @NotNull(message = "Informe a segunda peça") Long pieceBId,
        @NotNull(message = "Informe se combina ou não") Verdict verdict) {
}
