package io.github.gustavothemyus.vestiarium.sugestao;

import java.util.Set;

/**
 * O que o dia exige, já somando todas as ocasiões escolhidas (RN-24): a maior formalidade mínima, a união das
 * categorias proibidas, calçado fechado se qualquer uma pedir, e frio/quente se houver ambientes assim.
 */
public record Exigencias(int formalidadeMinima, boolean calcadoFechado, Set<Long> categoriasProibidas,
                         boolean frio, boolean quente) {
}
