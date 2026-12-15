package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import java.time.LocalDateTime;
import java.util.List;

public record LookResposta(Long id, String nome, boolean favorito, boolean incompleto, List<Long> ocasiaoIds,
                           List<PecaResumo> itens, LocalDateTime criadoEm) {
}
