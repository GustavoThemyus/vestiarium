package io.github.gustavothemyus.vestiarium.piece;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Catalogos saem como id; o front resolve o nome pelos catalogos que ja tem em cache. */
public record PieceResponse(Long id, String name, Slot slot, Long categoryId, Integer formality,
                           Integer thermalBand, Long primaryColorId, Long secondaryColorId, Long patternId,
                           Long fabricId, Long sleeveLengthId, String pieceLength, String mark,
                           boolean wornAlone, boolean aloneNotApplicable, String photoUrl, boolean available, int timesUsed,
                           LocalDate lastUse, List<Long> tagIds, LocalDateTime createdAt) {

    static PieceResponse from(Piece p) {
        return new PieceResponse(p.getId(), p.getName(), p.getSlot(), p.getCategoryId(), p.getFormality(),
                p.getThermalBand(), p.getPrimaryColorId(), p.getSecondaryColorId(), p.getPatternId(),
                p.getFabricId(), p.getSleeveLengthId(), p.getPieceLength(), p.getMarkedAt(),
                p.isWornAlone(), p.isAloneNotApplicable(), p.getPhotoUrl(), p.isAvailable(), p.getTimesUsed(), p.getLastUse(),
                p.getTagIds().stream().sorted().toList(), p.getCreatedAt());
    }
}
