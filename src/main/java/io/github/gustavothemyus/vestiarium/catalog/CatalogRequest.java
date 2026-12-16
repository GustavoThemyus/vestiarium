package io.github.gustavothemyus.vestiarium.catalog;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Extra fields only apply to the type that uses them (defaultSlot and openFootwear: category; hex and neutral:
 * color; order: sleeve).
 */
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
