package io.github.gustavothemyus.vestiarium.shared;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * "Today" is always in the user's time zone; the free server usually runs in UTC and would change the day at 9
 * pm.
 */
public final class Dates {

    public static final ZoneId TIME_ZONE = ZoneId.of("America/Sao_Paulo");

    private Dates() {
    }

    public static LocalDate today() {
        return LocalDate.now(TIME_ZONE);
    }
}
