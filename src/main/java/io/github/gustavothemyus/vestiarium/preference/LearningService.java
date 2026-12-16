package io.github.gustavothemyus.vestiarium.preference;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * RN-22: learns by counting, with no trained model. A used look adds 1 to each of its color pairs; a refusal
 * takes 1. After {@value #CONFIRMATIONS_TO_LEARN} confirmations the pair becomes a positive APRENDIDA
 * preference. A MANUAL preference is never changed (RN-21, RN-23) and a refusal never creates a "dislike" by
 * itself.
 */
@Service
public class LearningService {

    public static final int CONFIRMATIONS_TO_LEARN = 3;
    /** Lower bound of the count, so a run of refusals does not take dozens of uses to recover from. */
    public static final int FLOOR = -5;

    private final ColorPreferenceRepository repo;

    public LearningService(ColorPreferenceRepository repo) {
        this.repo = repo;
    }

    /** The look was used: each of its color pairs gains 1. */
    @Transactional
    public void confirm(Long userId, Collection<Long> pieceIds) {
        apply(userId, pieceIds, +1);
    }

    /** The suggested look was refused: each of its color pairs loses 1. */
    @Transactional
    public void refuse(Long userId, Collection<Long> pieceIds) {
        apply(userId, pieceIds, -1);
    }

    private void apply(Long userId, Collection<Long> pieceIds, int delta) {
        for (long[] pair : colorPairs(userId, pieceIds)) {
            Optional<ColorPreferenceRepository.Row> existing = repo.findByPair(userId, pair[0], pair[1]);
            if (existing.isPresent() && existing.get().origin() == PreferenceOrigin.MANUAL) {
                continue; // what the user marked always holds; do not count or learn over it
            }
            int weight = repo.addAffinity(userId, pair[0], pair[1], delta, FLOOR);
            if (weight >= CONFIRMATIONS_TO_LEARN) {
                if (existing.isPresent()) {
                    repo.updateWeight(userId, existing.get().id(), weight);
                } else {
                    repo.insert(userId, pair[0], pair[1], Verdict.COMBINA, weight, PreferenceOrigin.APRENDIDA);
                }
            } else if (existing.isPresent()) {
                repo.removeItem(userId, existing.get().id()); // fell below 3: no longer a preference
            }
        }
    }

    /** Pairs of different colors between different pieces, each pair only once per look. */
    static List<long[]> colorPairs(Map<Long, List<Long>> colorsByPiece) {
        List<List<Long>> lists = new ArrayList<>(colorsByPiece.values());
        Set<String> seen = new LinkedHashSet<>();
        List<long[]> pairs = new ArrayList<>();
        for (int i = 0; i < lists.size(); i++) {
            for (int j = i + 1; j < lists.size(); j++) {
                for (Long x : lists.get(i)) {
                    for (Long y : lists.get(j)) {
                        if (!x.equals(y) && seen.add(Math.min(x, y) + ":" + Math.max(x, y))) {
                            pairs.add(new long[]{Math.min(x, y), Math.max(x, y)});
                        }
                    }
                }
            }
        }
        return pairs;
    }

    private List<long[]> colorPairs(Long userId, Collection<Long> pieceIds) {
        return colorPairs(repo.pieceColors(userId, new LinkedHashSet<>(pieceIds)));
    }
}
