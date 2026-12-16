package io.github.gustavothemyus.vestiarium.stats;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import java.time.LocalDate;
import java.util.List;

/** RF-28: total de usos, data do ultimo uso e pecas nunca usadas. */
public record StatsResponse(int totalPieces, int neverUsedOnes, int totalUses, List<Item> items) {

    public record Item(Long id, String name, Long categoryId, Slot slot, Long primaryColorId, String photoUrl,
                       int timesUsed, LocalDate lastUse, boolean neverUsed) {
    }
}
