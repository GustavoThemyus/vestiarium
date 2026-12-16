package io.github.gustavothemyus.vestiarium.preference;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.List;

/**
 * Tudo o que o app sabe do gosto dela (RN-23): as preferências, com a origem, e o que está só em observação
 * (contagem ainda abaixo de 3 ou recusada), para nunca esconder por que sugeriu uma combinação.
 */
public record PreferencesResponse(List<Preference> preferences, List<Observation> underObservation) {

    public record Preference(Long id, Long colorAId, Long colorBId, Verdict verdict, int weight, PreferenceOrigin origin) {
    }

    public record Observation(Long colorAId, Long colorBId, int weight) {
    }
}
