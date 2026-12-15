package io.github.gustavothemyus.vestiarium.estatistica;

import io.github.gustavothemyus.vestiarium.peca.Slot;
import java.time.LocalDate;
import java.util.List;

/** RF-28: total de usos, data do ultimo uso e pecas nunca usadas. */
public record EstatisticaResposta(int totalPecas, int nuncaUsadas, int totalUsos, List<Item> itens) {

    public record Item(Long id, String nome, Long categoriaId, Slot slot, Long corPrimariaId, String fotoUrl,
                       int vezesUsada, LocalDate ultimoUso, boolean nuncaUsada) {
    }
}
