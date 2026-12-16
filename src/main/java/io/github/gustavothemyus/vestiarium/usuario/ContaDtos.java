package io.github.gustavothemyus.vestiarium.usuario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ContaDtos {
    private ContaDtos() {}

    /** `temSenha` falso = conta criada pelo Google que ainda nao definiu senha. */
    public record ContaResposta(Long id, String nome, String email, String fotoUrl, boolean temSenha, boolean google) {
        static ContaResposta de(Usuario u) {
            return new ContaResposta(u.getId(), u.getNome(), u.getEmail(), u.getFotoUrl(),
                    u.isSenhaDefinida(), u.getGoogleSub() != null);
        }
    }

    public record NomeRequest(@NotBlank(message = "Informe o nome") @Size(max = 80, message = "Nome muito longo") String nome) {}

    public record SenhaRequest(
            String senhaAtual, // obrigatoria, exceto na conta do Google que ainda nao tem senha
            @NotBlank(message = "Informe a nova senha")
            @Size(min = 8, message = "A senha precisa ter ao menos 8 caracteres") String novaSenha) {}
}
