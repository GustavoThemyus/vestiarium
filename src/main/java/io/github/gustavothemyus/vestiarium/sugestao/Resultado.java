package io.github.gustavothemyus.vestiarium.sugestao;

import java.util.List;

/** Até 5 looks ordenados e, quando faltam, os motivos de não haver mais. */
public record Resultado(List<LookSugerido> looks, List<String> avisos) {
}
