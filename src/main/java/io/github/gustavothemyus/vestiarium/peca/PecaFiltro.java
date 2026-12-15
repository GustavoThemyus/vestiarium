package io.github.gustavothemyus.vestiarium.peca;

import java.util.List;

/** Todos os campos opcionais e combinaveis (RF-14). Etiquetas acumulam: a peca precisa ter todas. */
public record PecaFiltro(Long categoria, Slot slot, Integer formalidadeMin, Integer formalidadeMax,
                         Integer faixaTermica, Long corPrimaria, Long estampa, Long tecido, Long comprimentoManga,
                         List<Long> etiquetas, Boolean disponivel, String busca) {
}
