package io.github.gustavothemyus.vestiarium.sugestao;

import io.github.gustavothemyus.vestiarium.peca.Slot;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Peça disponível, no formato que o motor precisa. Sem JPA, para o domínio ser testável sozinho. */
public record Candidata(Long id, String rotulo, Slot slot, Long categoriaId, Long corPrimariaId, Long corSecundariaId,
                        Integer formalidade, Integer faixaTermica, boolean estampada, boolean vesteSozinha,
                        boolean calcadoAberto, LocalDate ultimoUso, int vezesUsada, String fotoUrl) {

    List<Long> cores() {
        List<Long> c = new ArrayList<>(2);
        if (corPrimariaId != null) {
            c.add(corPrimariaId);
        }
        if (corSecundariaId != null) {
            c.add(corSecundariaId);
        }
        return c;
    }
}
