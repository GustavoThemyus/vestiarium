package io.github.gustavothemyus.vestiarium.piece;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import io.github.gustavothemyus.vestiarium.catalog.CatalogService;
import io.github.gustavothemyus.vestiarium.catalog.CatalogType;
import io.github.gustavothemyus.vestiarium.tag.Tag;
import io.github.gustavothemyus.vestiarium.tag.TagRepository;
import io.github.gustavothemyus.vestiarium.photo.PhotoStorage;
import io.github.gustavothemyus.vestiarium.look.LookRepository;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.shared.PageResponse;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PieceService {

    private final PieceRepository pieces;
    private final TagRepository tags;
    private final CatalogService catalog;
    private final LookRepository looksRepo;
    private final PhotoStorage photos;

    public PieceService(PieceRepository pieces, TagRepository tags, CatalogService catalog,
                       LookRepository looksRepo, PhotoStorage photos) {
        this.photos = photos;
        this.pieces = pieces;
        this.tags = tags;
        this.catalog = catalog;
        this.looksRepo = looksRepo;
    }

    /** Every access is filtered by user in the service layer (RNF-06). */
    @Transactional(readOnly = true)
    public PageResponse<PieceResponse> list(Long userId, PieceFilter filter, int page, int size) {
        Collection<Long> searchTags = List.of();
        if (filter.search() != null && !filter.search().isBlank()) {
            searchTags = tags.findByUserIdAndNameContainingIgnoreCase(userId, filter.search().trim())
                    .stream().map(Tag::getId).toList();
        }
        var result = pieces.findAll(PieceSpecs.from(userId, filter, searchTags),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id").descending()));
        return PageResponse.from(result.map(PieceResponse::from));
    }

    @Transactional(readOnly = true)
    public PieceResponse detail(Long userId, Long id) {
        return PieceResponse.from(find(userId, id));
    }

    @Transactional
    public PieceResponse create(Long userId, PieceRequest req) {
        Piece p = new Piece(userId);
        fill(userId, p, req);
        return PieceResponse.from(pieces.save(p));
    }

    @Transactional
    public PieceResponse update(Long userId, Long id, PieceRequest req) {
        Piece p = find(userId, id);
        fill(userId, p, req);
        return PieceResponse.from(p);
    }

    /**
     * RF-08 / RN-26: if the piece is in saved looks, it is only deleted with confirmation, and those looks are
     * marked incomplete instead of being removed.
     */
    @Transactional
    public void remove(Long userId, Long id, boolean confirm) {
        Piece p = find(userId, id);
        var looks = looksRepo.looksWithPiece(userId, id);
        if (!looks.isEmpty()) {
            if (!confirm) {
                String names = looks.stream().map(l -> l.name() == null ? Lang.t("sem nome") : l.name())
                        .collect(java.util.stream.Collectors.joining(", "));
                throw new BusinessException(HttpStatus.CONFLICT, "PIECE_IN_LOOKS",
                        Lang.t("Esta peça está em {0} look(s) salvo(s) ({1}). Excluir deixa esses looks incompletos.",
                                looks.size(), names), null);
            }
            looksRepo.markIncomplete(looks.stream().map(LookRepository.LookRow::id).toList());
        }
        String photo = p.getPhotoUrl();
        pieces.delete(p);
        photos.removeItem(photo);
    }

    public static final int PHOTO_MAX_BYTES = 1024 * 1024;

    /** Stores the photo and points the piece to it. The app already sends a JPEG of up to 300 KB (RNF-04). */
    @Transactional
    public PieceResponse setPhoto(Long userId, Long id, byte[] bytes) {
        Piece p = find(userId, id);
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PHOTO_INVALID", "Envie a foto da peça", "file");
        }
        if (bytes.length > PHOTO_MAX_BYTES) {
            throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, "PHOTO_TOO_LARGE", "A foto passa de 1 MB", "file");
        }
        String type = imageType(bytes);
        if (type == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PHOTO_INVALID",
                    "Use uma imagem JPEG, PNG ou WebP", "file");
        }
        String previous = p.getPhotoUrl();
        String url = photos.upload(userId, bytes, type);
        p.setPhoto(url);
        photos.removeItem(previous);
        return PieceResponse.from(p);
    }

    /** Checks the first bytes instead of trusting the type the client declared. */
    public static String imageType(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    /** Minimal data to draw looks; ignores ids that do not belong to the user. */
    @Transactional(readOnly = true)
    public List<PieceSummary> summaries(Long userId, Collection<Long> ids) {
        return pieces.findAllById(ids).stream()
                .filter(p -> p.getUserId().equals(userId)).map(PieceSummary::from).toList();
    }

    /** RN-07: using a look marks all its pieces at once. */
    @Transactional
    public void setAvailabilityInBatch(Long userId, Collection<Long> ids, boolean available) {
        pieces.findAllById(ids).stream().filter(p -> p.getUserId().equals(userId))
                .forEach(p -> p.setAvailable(available));
    }

    /** RF-26 / RN-05 / RN-06: mark or unmark use, free and manual. */
    @Transactional
    public PieceResponse setAvailability(Long userId, Long id, boolean available) {
        Piece p = find(userId, id);
        p.setAvailable(available);
        return PieceResponse.from(p);
    }

    private Piece find(Long userId, Long id) {
        return pieces.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PIECE_NOT_FOUND",
                        "Peça não encontrada", null));
    }

    private void fill(Long userId, Piece p, PieceRequest r) {
        // A new value must be active; what the piece already had still applies even if disabled (RN-25).
        catalog.validateReference(CatalogType.CATEGORY, userId, r.categoryId(), p.getCategoryId(), "categoryId");
        catalog.validateReference(CatalogType.COLOR, userId, r.primaryColorId(), p.getPrimaryColorId(), "primaryColorId");
        catalog.validateReference(CatalogType.COLOR, userId, r.secondaryColorId(), p.getSecondaryColorId(), "secondaryColorId");
        catalog.validateReference(CatalogType.PATTERN, userId, r.patternId(), p.getPatternId(), "patternId");
        catalog.validateReference(CatalogType.FABRIC, userId, r.fabricId(), p.getFabricId(), "fabricId");
        catalog.validateReference(CatalogType.FABRIC, userId, r.secondaryFabricId(), p.getSecondaryFabricId(),
                "secondaryFabricId");
        if (r.secondaryFabricId() != null
                && (r.fabricId() == null || r.secondaryFabricId().equals(r.fabricId()))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "SECONDARY_FABRIC_INVALID",
                    "O tecido secundário exige um principal diferente dele", "secondaryFabricId");
        }
        catalog.validateReference(CatalogType.SLEEVE_LENGTH, userId, r.sleeveLengthId(),
                p.getSleeveLengthId(), "sleeveLengthId");

        Slot slot = r.slot() != null ? r.slot()
                : catalog.findOrFail(CatalogType.CATEGORY, userId, r.categoryId(), "categoryId").defaultSlot();

        Set<Long> tagIds = new HashSet<>(r.tagIds() == null ? List.of() : r.tagIds());
        if (!tagIds.isEmpty() && tags.countByUserIdAndIdIn(userId, tagIds) != tagIds.size()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "TAG_INVALID",
                    "Etiqueta inexistente", "tagIds");
        }

        p.apply(r, slot);
        p.replaceTags(tagIds);
    }
}
