package io.github.gustavothemyus.vestiarium.sugestao;

import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import java.util.List;

public record SugestaoResposta(List<LookProposto> looks, List<String> avisos, String clima) {

    /** Faixas térmicas com e sem a terceira peça (RN-13); a com terceira vem nula quando o look não tem. */
    public record LookProposto(List<PecaResumo> itens, int pontuacao, List<String> motivos, List<String> alertas,
                               Integer formalidade, Integer faixaSemTerceira, Integer faixaComTerceira,
                               boolean comTerceiraPeca) {
    }
}
