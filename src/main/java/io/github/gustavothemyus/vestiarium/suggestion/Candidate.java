package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Peça disponível, no formato que o motor precisa. Sem JPA, para o domínio ser testável sozinho. */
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
