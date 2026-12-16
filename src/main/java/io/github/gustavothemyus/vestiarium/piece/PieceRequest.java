package io.github.gustavothemyus.vestiarium.piece;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Cadastro rapido (RF-09): categoria basta; o slot cai no slot padrao da categoria e o resto entra depois.
 * No PUT os campos substituem os atuais.
 */
public record PieceRequest(
        @Size(max = 120, message = "Nome com no máximo 120 caracteres") String name,
        @NotNull(message = "Informe a categoria") Long categoryId,
        Slot slot,
        @Min(value = 1, message = "Formalidade de 1 a 5") @Max(value = 5, message = "Formalidade de 1 a 5")
        Integer formality,
        @Min(value = 1, message = "Faixa térmica de 1 a 5") @Max(value = 5, message = "Faixa térmica de 1 a 5")
        Integer thermalBand,
        Long primaryColorId,
        Long secondaryColorId,
        Long patternId,
        Long fabricId,
        Long sleeveLengthId,
        @Size(max = 30, message = "Comprimento com no máximo 30 caracteres") String pieceLength,
        @Size(max = 80, message = "Marca com no máximo 80 caracteres") String brand,
        Boolean wornAlone,
        Boolean aloneNotApplicable,
        @Size(max = 500, message = "URL da foto longa demais") String photoUrl,
        List<Long> tagIds) {
}
