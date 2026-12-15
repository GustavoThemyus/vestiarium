package io.github.gustavothemyus.vestiarium.agenda;

import io.github.gustavothemyus.vestiarium.look.LookResposta;
import java.time.LocalDate;
import java.util.List;

/** Um dia do calendario; look nulo = dia livre. */
public record AgendaDia(LocalDate data, List<Long> ocasiaoIds, LookResposta look) {
}
