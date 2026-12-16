package io.github.gustavothemyus.vestiarium.catalog;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Campos extras so valem para o tipo que os usa (slotPadrao e calcadoAberto: categoria; hex e neutra: cor; ordem: manga). */
public record CatalogRequest(
        @NotBlank(message = "Informe o nome") @Size(max = 80, message = "Nome com no máximo 80 caracteres") String name,
        Slot defaultSlot,
        String hex,
        Boolean neutral,
        Integer order,
        Boolean openFootwear) {

    public static CatalogRequest name(String name) {
        return new CatalogRequest(name, null, null, null, null, null);
    }
}
