package io.github.gustavothemyus.vestiarium.piece;

import java.util.List;

/** All fields optional and combinable (RF-14). Tags accumulate: the piece must have all of them. */
public record PieceFilter(Long category, Slot slot, Integer formalityMin, Integer formalityMax,
                         Integer thermalBand, Long primaryColor, Long pattern, Long fabric, Long sleeveLength,
                         List<Long> tags, Boolean available, String search) {
}
