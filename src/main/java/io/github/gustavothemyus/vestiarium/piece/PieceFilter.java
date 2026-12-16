package io.github.gustavothemyus.vestiarium.piece;

import java.util.List;

/** Todos os campos opcionais e combinaveis (RF-14). Etiquetas acumulam: a peca precisa ter todas. */
public record PieceFilter(Long category, Slot slot, Integer formalityMin, Integer formalityMax,
                         Integer thermalBand, Long primaryColor, Long pattern, Long fabric, Long sleeveLength,
                         List<Long> tags, Boolean available, String search) {
}
