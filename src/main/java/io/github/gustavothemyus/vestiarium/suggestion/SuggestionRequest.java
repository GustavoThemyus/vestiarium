package io.github.gustavothemyus.vestiarium.suggestion;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** RF-23, RF-24, RF-29: uma ou mais ocasiões do dia e as restrições opcionais. */
public record SuggestionRequest(
        @NotEmpty(message = "Escolha ao menos uma ocasião") List<Long> occasionIds,
        List<Long> pinnedPieceIds,
        List<Long> excludedCategoryIds,
        Boolean requireLayer,
        /** Completa o look com até 2 acessórios compatíveis. Nulo = sim; false = só o que ela fixar. */
        Boolean includeAccessories,
        /** RF-25 (opcional): previsão do dia, em graus. O app envia quando ela liga "considerar o clima". */
        Double maxTemperatureC,
        Double minTemperatureC) {
}
