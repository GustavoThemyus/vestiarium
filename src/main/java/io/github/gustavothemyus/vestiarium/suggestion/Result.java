package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.List;

/** Up to 5 sorted looks and, when there are fewer, the reasons why. */
public record Result(List<SuggestedLook> looks, List<String> notices) {
}
