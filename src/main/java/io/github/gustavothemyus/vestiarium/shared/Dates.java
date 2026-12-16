package io.github.gustavothemyus.vestiarium.shared;

import java.time.LocalDate;
import java.time.ZoneId;

/** "Hoje" sempre no fuso dela; o servidor gratuito costuma rodar em UTC e viraria o dia as 21h. */
public final class Dates {

    public static final ZoneId TIME_ZONE = ZoneId.of("America/Sao_Paulo");

    private Dates() {
    }

    public static LocalDate today() {
        return LocalDate.now(TIME_ZONE);
    }
}
