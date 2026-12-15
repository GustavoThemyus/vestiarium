package io.github.gustavothemyus.vestiarium.catalogo;

import io.github.gustavothemyus.vestiarium.peca.Slot;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Campos extras so valem para o tipo que os usa (slotPadrao: categoria; hex e neutra: cor; ordem: manga). */
public record CatalogoRequest(
        @NotBlank(message = "Informe o nome") @Size(max = 80, message = "Nome com no máximo 80 caracteres") String nome,
        Slot slotPadrao,
        String hex,
        Boolean neutra,
        Integer ordem) {

    public static CatalogoRequest nome(String nome) {
        return new CatalogoRequest(nome, null, null, null, null);
    }
}
