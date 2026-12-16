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
 * RN-22: aprende por contagem, sem modelo treinado. Look usado soma 1 a cada par de cores; recusa tira 1.
 * Com {@value #CONFIRMACOES_PARA_APRENDER} confirmações o par vira preferência positiva APRENDIDA.
 * Preferência MANUAL nunca é alterada (RN-21, RN-23) e recusa nunca cria "não gosta" sozinha.
 */
@Service
public class LearningService {

    public static final int CONFIRMATIONS_TO_LEARN = 3;
    /** Limite inferior da contagem, para uma sequência de recusas não exigir dezenas de usos para recuperar. */
    public static final int FLOOR = -5;

    private final ColorPreferenceRepository repo;

    public LearningService(ColorPreferenceRepository repo) {
        this.repo = repo;
    }

    /** O look foi usado: cada par de cores dele ganha 1. */
    @Transactional
    public void confirm(Long userId, Collection<Long> pieceIds) {
        apply(userId, pieceIds, +1);
    }

    /** O look sugerido foi recusado: cada par de cores dele perde 1. */
    @Transactional
    public void refuse(Long userId, Collection<Long> pieceIds) {
        apply(userId, pieceIds, -1);
    }

    private void apply(Long userId, Collection<Long> pieceIds, int delta) {
        for (long[] pair : colorPairs(userId, pieceIds)) {
            Optional<ColorPreferenceRepository.Row> existing = repo.findByPair(userId, pair[0], pair[1]);
            if (existing.isPresent() && existing.get().origin() == PreferenceOrigin.MANUAL) {
                continue; // o que ela marcou vale sempre; não conta nem aprende por cima
            }
            int weight = repo.addAffinity(userId, pair[0], pair[1], delta, FLOOR);
            if (weight >= CONFIRMATIONS_TO_LEARN) {
                if (existing.isPresent()) {
                    repo.updateWeight(userId, existing.get().id(), weight);
                } else {
                    repo.insert(userId, pair[0], pair[1], Verdict.COMBINA, weight, PreferenceOrigin.APRENDIDA);
                }
            } else if (existing.isPresent()) {
                repo.removeItem(userId, existing.get().id()); // caiu abaixo de 3: deixa de ser preferência
            }
        }
    }

    /** Pares de cores diferentes entre peças diferentes, cada par uma vez só por look. */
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
