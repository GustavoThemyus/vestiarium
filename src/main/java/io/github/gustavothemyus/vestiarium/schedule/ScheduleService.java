package io.github.gustavothemyus.vestiarium.schedule;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import io.github.gustavothemyus.vestiarium.look.LookResponse;
import io.github.gustavothemyus.vestiarium.look.LookService;
import io.github.gustavothemyus.vestiarium.shared.Dates;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * RF-27. RN-08: scheduling does not reserve or block a piece today; it only records which look applies on which
 * day.
 */
@Service
public class ScheduleService {

    static final int DAYS = 30;

    private final ScheduleRepository schedule;
    private final LookService looks;

    public ScheduleService(ScheduleRepository schedule, LookService looks) {
        this.schedule = schedule;
        this.looks = looks;
    }

    /** Thirty days from {@code start} (default: today), free days included. */
    @Transactional(readOnly = true)
    public List<ScheduleDay> nextDays(Long userId, LocalDate start) {
        LocalDate from = start != null ? start : Dates.today();
        LocalDate to = from.plusDays(DAYS - 1L);
        var rows = schedule.entre(userId, from, to);
        Map<LocalDate, ScheduleRepository.Row> byDate = rows.stream()
                .collect(Collectors.toMap(ScheduleRepository.Row::date, Function.identity()));
        Map<Long, LookResponse> looksById = looks.detailMany(userId,
                rows.stream().map(ScheduleRepository.Row::lookId).distinct().toList())
                .stream().collect(Collectors.toMap(LookResponse::id, Function.identity()));
        Map<Long, List<Long>> occasions = schedule.occasions(rows.stream().map(ScheduleRepository.Row::id).toList());

        List<ScheduleDay> days = new ArrayList<>();
        for (int i = 0; i < DAYS; i++) {
            LocalDate d = from.plusDays(i);
            var row = byDate.get(d);
            days.add(row == null ? new ScheduleDay(d, List.of(), null)
                    : new ScheduleDay(d, occasions.getOrDefault(row.id(), List.of()), looksById.get(row.lookId())));
        }
        return days;
    }

    @Transactional
    public ScheduleDay book(Long userId, LocalDate date, ScheduleRequest req) {
        if (date.isBefore(Dates.today())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "DATE_IN_PAST",
                    "Só dá para agendar para hoje ou datas futuras", "date");
        }
        if (date.isAfter(Dates.today().plusDays(DAYS - 1L))) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "DATE_TOO_FAR",
                    Lang.t("A agenda vai até {0} dias à frente", DAYS), "date");
        }
        LookResponse look = looks.detail(userId, req.lookId());
        if (look.incomplete()) {
            throw new BusinessException(HttpStatus.CONFLICT, "LOOK_INCOMPLETE",
                    "Este look perdeu peças. Edite-o antes de agendar.", "lookId");
        }
        List<Long> occasions = req.occasionIds() == null ? look.occasionIds()
                : new ArrayList<>(new LinkedHashSet<>(req.occasionIds()));
        if (schedule.countOccasions(userId, occasions) != occasions.size()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "OCCASION_INVALID", "Ocasião inexistente", "occasionIds");
        }
        Long id = schedule.save(userId, date, look.id());
        schedule.replaceOccasions(id, occasions);
        return new ScheduleDay(date, occasions, look);
    }

    @Transactional
    public void removeItem(Long userId, LocalDate date) {
        schedule.removeItem(userId, date);
    }
}
