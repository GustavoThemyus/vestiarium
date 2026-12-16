package io.github.gustavothemyus.vestiarium.schedule;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** If occasionIds comes null, the occasion saved on the look applies. */
public record ScheduleRequest(@NotNull(message = "Escolha um look") Long lookId, List<Long> occasionIds) {
}
