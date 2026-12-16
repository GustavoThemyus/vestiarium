package io.github.gustavothemyus.vestiarium.catalog;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.gustavothemyus.vestiarium.piece.Slot;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CatalogResponse(Long id, String name, boolean active, Slot defaultSlot, String hex, Boolean neutral,
                               Integer order, Boolean openFootwear) {
}
