package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.Set;

/**
 * O que o dia exige, já somando todas as ocasiões escolhidas (RN-24): a maior formalidade mínima, a união das
 * categorias proibidas, calçado fechado se qualquer uma pedir, e frio/quente se houver ambientes assim.
 */
public record Requirements(int minimumFormality, boolean closedFootwear, Set<Long> bannedCategories,
                         boolean cold, boolean hot) {
}
