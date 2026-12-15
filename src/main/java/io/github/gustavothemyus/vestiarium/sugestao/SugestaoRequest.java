package io.github.gustavothemyus.vestiarium.sugestao;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** RF-23, RF-24, RF-29: uma ou mais ocasiões do dia e as restrições opcionais. */
public record SugestaoRequest(
        @NotEmpty(message = "Escolha ao menos uma ocasião") List<Long> ocasiaoIds,
        List<Long> pecaFixaIds,
        List<Long> excluirCategoriaIds,
        Boolean exigirTerceiraPeca,
        /** RF-25 (opcional): previsão do dia, em graus. O app envia quando ela liga "considerar o clima". */
        Double temperaturaMaximaC,
        Double temperaturaMinimaC) {
}
