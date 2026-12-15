package io.github.gustavothemyus.vestiarium.look;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record LookRequest(
        @Size(max = 120, message = "Nome com até 120 caracteres") String nome,
        List<Long> ocasiaoIds,
        @NotEmpty(message = "Escolha ao menos uma peça") List<Long> pecaIds) {
}
