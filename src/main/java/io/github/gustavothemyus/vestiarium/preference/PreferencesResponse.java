package io.github.gustavothemyus.vestiarium.preference;

import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.List;

/**
 * Everything the app knows about the user's taste (RN-23): the preferences, with their origin, and what is only
 * being watched (count still below 3, or refused), so it never hides why it suggested a combination.
 */
public record PreferencesResponse(List<Preference> preferences, List<Observation> underObservation) {

    public record Preference(Long id, Long colorAId, Long colorBId, Verdict verdict, int weight, PreferenceOrigin origin) {
    }

    public record Observation(Long colorAId, Long colorBId, int weight) {
    }
}
