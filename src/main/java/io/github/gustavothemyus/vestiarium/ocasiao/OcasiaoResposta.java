package io.github.gustavothemyus.vestiarium.ocasiao;

import java.util.List;

public record OcasiaoResposta(Long id, String nome, int formalidadeMinima, boolean exigeCalcadoFechado, boolean ativo,
                              List<Long> categoriasProibidasIds) {
}
