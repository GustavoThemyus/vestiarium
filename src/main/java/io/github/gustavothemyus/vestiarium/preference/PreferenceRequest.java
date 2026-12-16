package io.github.gustavothemyus.vestiarium.preference;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import jakarta.validation.constraints.NotNull;

public record PreferenceRequest(
        @NotNull(message = "Escolha a primeira cor") Long colorAId,
        @NotNull(message = "Escolha a segunda cor") Long colorBId,
        @NotNull(message = "Informe se gosta ou não gosta") Verdict verdict) {
}
