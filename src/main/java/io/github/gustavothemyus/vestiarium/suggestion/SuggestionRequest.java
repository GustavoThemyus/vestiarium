package io.github.gustavothemyus.vestiarium.suggestion;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** RF-23, RF-24, RF-29: one or more occasions of the day and the optional restrictions. */
public record SuggestionRequest(
        @NotEmpty(message = "Escolha ao menos uma ocasião") List<Long> occasionIds,
        List<Long> pinnedPieceIds,
        List<Long> excludedCategoryIds,
        Boolean requireLayer,
        /** Completes the look with up to 2 compatible accessories. Null = yes; false = only the pinned ones. */
        Boolean includeAccessories,
        /**
         * RF-25 (optional): forecast for the day, in degrees. The app sends it when "consider the weather" is
         * on.
         */
        Double maxTemperatureC,
        Double minTemperatureC) {
}
