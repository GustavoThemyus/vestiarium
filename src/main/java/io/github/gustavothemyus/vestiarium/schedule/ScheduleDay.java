package io.github.gustavothemyus.vestiarium.schedule;

import io.github.gustavothemyus.vestiarium.look.LookResponse;
import java.time.LocalDate;
import java.util.List;

/** Um dia do calendario; look nulo = dia livre. */
public record ScheduleDay(LocalDate date, List<Long> occasionIds, LookResponse look) {
}
