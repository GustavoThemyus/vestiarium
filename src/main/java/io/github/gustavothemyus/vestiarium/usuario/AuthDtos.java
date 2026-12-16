package io.github.gustavothemyus.vestiarium.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegistrarRequest(
            @NotBlank(message = "Informe o nome") String nome,
            @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") String email,
            @NotBlank(message = "Informe a senha") @Size(min = 8, message = "A senha precisa ter ao menos 8 caracteres") String senha) {}

    public record LoginRequest(
            @NotBlank(message = "Informe o e-mail") String email,
            @NotBlank(message = "Informe a senha") String senha) {}

    public record GoogleRequest(@NotBlank(message = "Falta o token do Google") String credential) {}

    public record GoogleConfigResposta(String clientId) {}

    public record TokenResposta(String token, String tipo, long expiraEmSegundos) {}
}
