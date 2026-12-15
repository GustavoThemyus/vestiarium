package io.github.gustavothemyus.vestiarium.preferencia;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.util.List;

/**
 * Tudo o que o app sabe do gosto dela (RN-23): as preferências, com a origem, e o que está só em observação
 * (contagem ainda abaixo de 3 ou recusada), para nunca esconder por que sugeriu uma combinação.
 */
public record PreferenciasResposta(List<Preferencia> preferencias, List<Observacao> emObservacao) {

    public record Preferencia(Long id, Long corAId, Long corBId, Veredito veredito, int peso, OrigemPreferencia origem) {
    }

    public record Observacao(Long corAId, Long corBId, int peso) {
    }
}
