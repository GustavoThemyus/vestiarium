package io.github.gustavothemyus.vestiarium.piece;

/** Minimal piece data to draw a look (collage, schedule). */
public record PieceSummary(Long id, String name, Slot slot, Long categoryId, Long primaryColorId, String photoUrl,
                         boolean available) {

    public static PieceSummary from(Piece p) {
        return new PieceSummary(p.getId(), p.getName(), p.getSlot(), p.getCategoryId(), p.getPrimaryColorId(),
                p.getPhotoUrl(), p.isAvailable());
    }
}
