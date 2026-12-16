package io.github.gustavothemyus.vestiarium.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AccountDtos {
    private AccountDtos() {}

    /** `temSenha` falso = conta criada pelo Google que ainda nao definiu senha. */
    public record AccountResponse(Long id, String name, String email, String photoUrl, boolean hasPassword, boolean google) {
        static AccountResponse from(User u) {
            return new AccountResponse(u.getId(), u.getName(), u.getEmail(), u.getPhotoUrl(),
                    u.isPasswordSet(), u.getGoogleSub() != null);
        }
    }

    public record NameRequest(@NotBlank(message = "Informe o nome") @Size(max = 80, message = "Nome muito longo") String name) {}

    public record PasswordRequest(
            String currentPassword, // obrigatoria, exceto na conta do Google que ainda nao tem senha
            @NotBlank(message = "Informe a nova senha")
            @Size(min = 8, message = "A senha precisa ter ao menos 8 caracteres") String newPassword) {}
}
