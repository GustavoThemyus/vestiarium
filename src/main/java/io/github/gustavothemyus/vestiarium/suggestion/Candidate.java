package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** An available piece, in the shape the engine needs. No JPA, so the domain can be tested on its own. */
public record Candidate(Long id, String label, Slot slot, Long categoryId, Long primaryColorId, Long secondaryColorId,
                        Integer formality, Integer thermalBand, boolean patterned, boolean wornAlone,
                        boolean openFootwear, LocalDate lastUse, int timesUsed, String photoUrl) {

    List<Long> colors() {
        List<Long> c = new ArrayList<>(2);
        if (primaryColorId != null) {
            c.add(primaryColorId);
        }
        if (secondaryColorId != null) {
            c.add(secondaryColorId);
        }
        return c;
    }
}
