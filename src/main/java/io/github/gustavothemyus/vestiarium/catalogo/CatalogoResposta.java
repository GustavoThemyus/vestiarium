package io.github.gustavothemyus.vestiarium.catalogo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.gustavothemyus.vestiarium.peca.Slot;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CatalogoResposta(Long id, String nome, boolean ativo, Slot slotPadrao, String hex, Boolean neutra,
                               Integer ordem, Boolean calcadoAberto) {
}
