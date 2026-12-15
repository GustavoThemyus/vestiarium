package io.github.gustavothemyus.vestiarium.sugestao;

import java.util.Set;

/** RF-24: fixar peças, excluir categorias e exigir terceira peça. */
public record Restricoes(Set<Long> pecasFixas, Set<Long> categoriasExcluidas, boolean exigirTerceiraPeca) {

    public static Restricoes nenhuma() {
        return new Restricoes(Set.of(), Set.of(), false);
    }
}
