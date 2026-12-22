package io.github.gustavothemyus.vestiarium.piece;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Quick registration (RF-09): the category is enough; the slot falls back to the category's default and the rest
 * comes later. On PUT the fields replace the current ones.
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
        Long secondaryFabricId,
        Long sleeveLengthId,
        @Size(max = 30, message = "Comprimento com no máximo 30 caracteres") String pieceLength,
        @Size(max = 80, message = "Marca com no máximo 80 caracteres") String brand,
        Boolean wornAlone,
        Boolean aloneNotApplicable,
        @Size(max = 500, message = "URL da foto longa demais") String photoUrl,
        List<Long> tagIds) {
}
