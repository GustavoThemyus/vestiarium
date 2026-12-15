package io.github.gustavothemyus.vestiarium.sugestao;

import java.util.Set;

/** RF-24: fixar peças, excluir categorias, exigir terceira peça e completar com acessórios. */
public record Restricoes(Set<Long> pecasFixas, Set<Long> categoriasExcluidas, boolean exigirTerceiraPeca,
                         boolean incluirAcessorios) {

    /** Sem acessórios sugeridos: só entram os que ela fixou. */
    public Restricoes(Set<Long> pecasFixas, Set<Long> categoriasExcluidas, boolean exigirTerceiraPeca) {
        this(pecasFixas, categoriasExcluidas, exigirTerceiraPeca, false);
    }

    public static Restricoes nenhuma() {
        return new Restricoes(Set.of(), Set.of(), false, false);
    }
}
