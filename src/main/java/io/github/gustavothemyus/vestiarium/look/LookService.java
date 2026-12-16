package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.look.LookRepository.ItemRow;
import io.github.gustavothemyus.vestiarium.look.LookRepository.LookRow;
import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.preference.LearningService;
import io.github.gustavothemyus.vestiarium.piece.PieceService;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LookService {

    private final LookRepository looks;
    private final PieceService pieces;
    private final LearningService learning;

    public LookService(LookRepository looks, PieceService pieces, LearningService learning) {
        this.looks = looks;
        this.pieces = pieces;
        this.learning = learning;
    }

    @Transactional(readOnly = true)
    public List<LookResponse> list(Long userId, boolean favoritesOnly) {
        return build(userId, looks.list(userId, favoritesOnly));
    }

    @Transactional(readOnly = true)
    public LookResponse detail(Long userId, Long id) {
        return build(userId, List.of(find(userId, id))).get(0);
    }

    @Transactional(readOnly = true)
    public List<LookResponse> detailMany(Long userId, Collection<Long> ids) {
        return build(userId, looks.findMany(userId, ids));
    }

    @Transactional
    public LookResponse create(Long userId, LookRequest req) {
        var items = validateComposition(userId, req);
        var occasions = validateOccasions(userId, req.occasionIds());
        Long id = looks.insert(userId, nameOrNull(req.name()));
        save(id, items, occasions);
        return detail(userId, id);
    }

    @Transactional
    public LookResponse update(Long userId, Long id, LookRequest req) {
        find(userId, id);
        var items = validateComposition(userId, req);
        var occasions = validateOccasions(userId, req.occasionIds());
        looks.update(userId, id, nameOrNull(req.name()));
        save(id, items, occasions);
        return detail(userId, id);
    }

    @Transactional
    public void remove(Long userId, Long id) {
        find(userId, id);
        looks.remove(userId, id);
    }

    /** RF-22 (opcional). */
    @Transactional
    public LookResponse markFavorite(Long userId, Long id, boolean favorite) {
        find(userId, id);
        looks.setFavorite(userId, id, favorite);
        return detail(userId, id);
    }

    /** RN-07: marca todas as pecas do look como usadas de uma vez. */
    @Transactional
    public LookResponse use(Long userId, Long id) {
        LookRow l = find(userId, id);
        if (l.incomplete()) {
            throw new BusinessException(HttpStatus.CONFLICT, "LOOK_INCOMPLETE",
                    "Este look perdeu peças. Edite-o antes de usar.", null);
        }
        List<Long> ids = pieceIdsOf(id);
        pieces.setAvailabilityInBatch(userId, ids, false);
        learning.confirm(userId, ids); // RN-22: look usado reforça os pares de cores dele
        return detail(userId, id);
    }

    /** RN-06: desmarcar e livre e manual; aqui libera o look inteiro de uma vez. */
    @Transactional
    public LookResponse release(Long userId, Long id) {
        find(userId, id);
        pieces.setAvailabilityInBatch(userId, pieceIdsOf(id), true);
        return detail(userId, id);
    }

    public LookRow find(Long userId, Long id) {
        return looks.find(userId, id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                "LOOK_NAO_ENCONTRADO", "Look não encontrado", null));
    }

    private List<Long> pieceIdsOf(Long lookId) {
        return looks.items(List.of(lookId)).stream().map(ItemRow::pieceId).toList();
    }

    private List<PieceSummary> validateComposition(Long userId, LookRequest req) {
        List<Long> ids = req.pieceIds();
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "LOOK_REPEATED_PIECE",
                    "A mesma peça não pode aparecer duas vezes no look", "pieceIds");
        }
        List<PieceSummary> found = pieces.summaries(userId, ids);
        if (found.size() != ids.size()) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "PIECE_NOT_FOUND", "Peça não encontrada", "pieceIds");
        }
        LookValidator.validate(found);
        return found;
    }

    private List<Long> validateOccasions(Long userId, List<Long> ids) {
        List<Long> onlyOnes = ids == null ? List.of() : new ArrayList<>(new LinkedHashSet<>(ids));
        if (looks.countOccasions(userId, onlyOnes) != onlyOnes.size()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "OCCASION_INVALID", "Ocasião inexistente", "occasionIds");
        }
        return onlyOnes;
    }

    private void save(Long id, List<PieceSummary> items, List<Long> occasions) {
        looks.replaceItems(id, items.stream().map(p -> new ItemRow(id, p.id(), p.slot())).toList());
        looks.replaceOccasions(id, occasions);
    }

    private static String nameOrNull(String name) {
        return name == null || name.isBlank() ? null : name.trim();
    }

    private List<LookResponse> build(Long userId, List<LookRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> ids = rows.stream().map(LookRow::id).toList();
        List<ItemRow> items = looks.items(ids);
        Map<Long, PieceSummary> summaries = pieces.summaries(userId, items.stream().map(ItemRow::pieceId).distinct().toList())
                .stream().collect(Collectors.toMap(PieceSummary::id, Function.identity()));
        Map<Long, List<Long>> occasions = looks.occasions(ids);
        Map<Long, List<PieceSummary>> byLook = items.stream().collect(Collectors.groupingBy(ItemRow::lookId,
                Collectors.mapping(i -> summaries.get(i.pieceId()), Collectors.toList())));
        return rows.stream().map(l -> new LookResponse(l.id(), l.name(), l.favorite(), l.incomplete(),
                occasions.getOrDefault(l.id(), List.of()),
                byLook.getOrDefault(l.id(), List.of()).stream()
                        .filter(java.util.Objects::nonNull)
                        .sorted(Comparator.comparingInt(p -> LookValidator.collageOrder(p.slot()))).toList(),
                l.createdOn())).toList();
    }
}
