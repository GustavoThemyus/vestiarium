package io.github.gustavothemyus.vestiarium.suggestion;

import java.util.List;

/** Até 5 looks ordenados e, quando faltam, os motivos de não haver mais. */
public record Result(List<SuggestedLook> looks, List<String> notices) {
}
