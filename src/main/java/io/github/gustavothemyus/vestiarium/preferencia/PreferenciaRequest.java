package io.github.gustavothemyus.vestiarium.preferencia;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import jakarta.validation.constraints.NotNull;

public record PreferenciaRequest(
        @NotNull(message = "Escolha a primeira cor") Long corAId,
        @NotNull(message = "Escolha a segunda cor") Long corBId,
        @NotNull(message = "Informe se gosta ou não gosta") Veredito veredito) {
}
