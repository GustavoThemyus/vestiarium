package io.github.gustavothemyus.vestiarium.shared;

import java.time.LocalDate;
import java.time.ZoneId;

/** "Hoje" sempre no fuso dela; o servidor gratuito costuma rodar em UTC e viraria o dia as 21h. */
public final class Datas {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private Datas() {
    }

    public static LocalDate hoje() {
        return LocalDate.now(FUSO);
    }
}
