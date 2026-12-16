package io.github.gustavothemyus.vestiarium.schedule;

import io.github.gustavothemyus.vestiarium.look.LookResponse;
import java.time.LocalDate;
import java.util.List;

/** A calendar day; null look = free day. */
public record ScheduleDay(LocalDate date, List<Long> occasionIds, LookResponse look) {
}
