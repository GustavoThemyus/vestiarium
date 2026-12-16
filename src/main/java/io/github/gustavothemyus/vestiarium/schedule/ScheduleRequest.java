package io.github.gustavothemyus.vestiarium.schedule;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Se ocasiaoIds vier nulo, vale a ocasiao salva no proprio look. */
public record ScheduleRequest(@NotNull(message = "Escolha um look") Long lookId, List<Long> occasionIds) {
}
