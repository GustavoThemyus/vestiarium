package io.github.gustavothemyus.vestiarium.occasion;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Dress code of the occasion (RN-09): minimum formality, closed footwear and banned categories. */
public record OccasionRequest(
        @NotBlank(message = "Informe o nome") @Size(max = 80, message = "Nome com no máximo 80 caracteres") String name,
        @NotNull(message = "Informe a formalidade mínima") @Min(value = 1, message = "Formalidade de 1 a 5")
        @Max(value = 5, message = "Formalidade de 1 a 5") Integer minimumFormality,
        Boolean requiresClosedFootwear,
        ThermalEnvironment thermalEnvironment,
        List<Long> bannedCategoryIds) {
}
