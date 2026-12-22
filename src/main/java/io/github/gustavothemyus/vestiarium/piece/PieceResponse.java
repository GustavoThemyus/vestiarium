package io.github.gustavothemyus.vestiarium.piece;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Catalogs go out as ids; the front end resolves names from the catalogs it has cached. */
public record PieceResponse(Long id, String name, Slot slot, Long categoryId, Integer formality,
                           Integer thermalBand, Long primaryColorId, Long secondaryColorId, Long patternId,
                           Long fabricId, Long secondaryFabricId, Long sleeveLengthId, String pieceLength, String brand,
                           boolean wornAlone, boolean aloneNotApplicable, String photoUrl, boolean available, int timesUsed,
                           LocalDate lastUse, List<Long> tagIds, LocalDateTime createdAt) {

    static PieceResponse from(Piece p) {
        return new PieceResponse(p.getId(), p.getName(), p.getSlot(), p.getCategoryId(), p.getFormality(),
                p.getThermalBand(), p.getPrimaryColorId(), p.getSecondaryColorId(), p.getPatternId(),
                p.getFabricId(), p.getSecondaryFabricId(), p.getSleeveLengthId(), p.getPieceLength(), p.getBrand(),
                p.isWornAlone(), p.isAloneNotApplicable(), p.getPhotoUrl(), p.isAvailable(), p.getTimesUsed(), p.getLastUse(),
                p.getTagIds().stream().sorted().toList(), p.getCreatedAt());
    }
}
