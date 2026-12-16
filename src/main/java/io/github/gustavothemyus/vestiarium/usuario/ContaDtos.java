package io.github.gustavothemyus.vestiarium.usuario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ContaDtos {
    private ContaDtos() {}

    public record ContaResposta(Long id, String nome, String email, String fotoUrl) {
        static ContaResposta de(Usuario u) {
            return new ContaResposta(u.getId(), u.getNome(), u.getEmail(), u.getFotoUrl());
        }
    }

    public record NomeRequest(@NotBlank(message = "Informe o nome") @Size(max = 80, message = "Nome muito longo") String nome) {}

    public record SenhaRequest(
            @NotBlank(message = "Informe a senha atual") String senhaAtual,
            @NotBlank(message = "Informe a nova senha")
            @Size(min = 8, message = "A senha precisa ter ao menos 8 caracteres") String novaSenha) {}
}
