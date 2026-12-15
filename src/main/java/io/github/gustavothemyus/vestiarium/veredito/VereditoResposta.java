package io.github.gustavothemyus.vestiarium.veredito;

import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import io.github.gustavothemyus.vestiarium.shared.Veredito;

public record VereditoResposta(Long id, PecaResumo pecaA, PecaResumo pecaB, Veredito veredito) {
}
