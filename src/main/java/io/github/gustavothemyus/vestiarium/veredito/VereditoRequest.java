package io.github.gustavothemyus.vestiarium.veredito;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import jakarta.validation.constraints.NotNull;

public record VereditoRequest(
        @NotNull(message = "Informe a primeira peça") Long pecaAId,
        @NotNull(message = "Informe a segunda peça") Long pecaBId,
        @NotNull(message = "Informe se combina ou não") Veredito veredito) {
}
