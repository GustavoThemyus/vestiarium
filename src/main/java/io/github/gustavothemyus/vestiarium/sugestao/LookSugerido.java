package io.github.gustavothemyus.vestiarium.sugestao;

import java.util.List;

/** Um look proposto, com a explicação de cada ponto (RN-23) e os alertas que não o eliminam. */
public record LookSugerido(List<Candidata> itens, int pontuacao, List<String> motivos, List<String> alertas,
                           Integer formalidade, Integer faixaSemTerceira, Integer faixaComTerceira,
                           boolean comTerceiraPeca) {
}
