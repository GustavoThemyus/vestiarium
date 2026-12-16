package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.Set;

/**
 * What the day requires, already adding up every chosen occasion (RN-24): the highest minimum formality, the
 * union of banned categories, closed footwear if any asks for it, and cold/hot if there are such places.
 */
public record Requirements(int minimumFormality, boolean closedFootwear, Set<Long> bannedCategories,
                         boolean cold, boolean hot) {
}
