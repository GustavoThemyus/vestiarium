package io.github.gustavothemyus.vestiarium.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Informe o nome") String name,
            @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") String email,
            @NotBlank(message = "Informe a senha") @Size(min = 8, message = "A senha precisa ter ao menos 8 caracteres") String password) {}

    public record LoginRequest(
            @NotBlank(message = "Informe o e-mail") String email,
            @NotBlank(message = "Informe a senha") String password) {}

    public record GoogleRequest(@NotBlank(message = "Falta o token do Google") String credential) {}

    public record GoogleConfigResponse(String clientId) {}

    public record TokenResponse(String token, String type, long expiresInSeconds) {}
}
