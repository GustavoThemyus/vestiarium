package io.github.gustavothemyus.vestiarium.usuario;

import io.github.gustavothemyus.vestiarium.catalogo.SeedInicialService;
import io.github.gustavothemyus.vestiarium.config.JwtService;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import io.github.gustavothemyus.vestiarium.usuario.AuthDtos.*;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final SeedInicialService seed;
    private final GoogleTokenVerifier google;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder, JwtService jwt,
                       SeedInicialService seed, GoogleTokenVerifier google) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.jwt = jwt;
        this.seed = seed;
        this.google = google;
    }

    @Transactional
    public TokenResposta registrar(RegistrarRequest req) {
        String email = req.email().trim().toLowerCase();
        if (usuarios.existsByEmail(email)) {
            throw new NegocioException(HttpStatus.CONFLICT, "EMAIL_EM_USO", "E-mail já cadastrado", "email");
        }
        Usuario u = usuarios.save(new Usuario(email, encoder.encode(req.senha()), req.nome().trim()));
        seed.criarPara(u.getId()); // catalogos iniciais e preferencias de cor, na mesma transacao
        return token(u);
    }

    @Transactional(readOnly = true)
    public TokenResposta login(LoginRequest req) {
        Usuario u = usuarios.findByEmail(req.email().trim().toLowerCase())
                .filter(x -> encoder.matches(req.senha(), x.getSenhaHash()))
                .orElseThrow(() -> new NegocioException(HttpStatus.UNAUTHORIZED,
                        "CREDENCIAIS_INVALIDAS", "E-mail ou senha incorretos", null));
        return token(u);
    }

    /**
     * Entra (ou cria a conta) com o token de identidade do Google. O e-mail verificado liga ao cadastro que ja
     * existir; depois da primeira vez a conta e achada pelo "sub", que nao muda nem se o e-mail mudar.
     */
    @Transactional
    public TokenResposta entrarComGoogle(String credential) {
        var id = google.verificar(credential);
        if (!id.emailVerificado()) {
            throw new NegocioException(HttpStatus.UNAUTHORIZED, "GOOGLE_EMAIL_NAO_VERIFICADO",
                    "O Google ainda não verificou este e-mail", null);
        }
        Usuario u = usuarios.findByGoogleSub(id.sub()).orElse(null);
        if (u == null) {
            u = usuarios.findByEmail(id.email()).orElse(null);
            if (u != null) {
                if (u.getGoogleSub() != null) { // o e-mail ja esta ligado a outra conta Google
                    throw new NegocioException(HttpStatus.CONFLICT, "GOOGLE_CONTA_DIFERENTE",
                            "Este e-mail já está ligado a outra conta do Google", null);
                }
                u.vincularGoogle(id.sub());
            } else {
                String nome = id.nome() == null || id.nome().isBlank() ? id.email().substring(0, id.email().indexOf('@')) : id.nome().trim();
                u = usuarios.save(Usuario.doGoogle(id.email(), encoder.encode(UUID.randomUUID().toString()), nome, id.sub()));
                seed.criarPara(u.getId());
            }
        }
        return token(u);
    }

    public GoogleConfigResposta configGoogle() {
        return new GoogleConfigResposta(google.ativo() ? google.clientId() : null);
    }

    private TokenResposta token(Usuario u) {
        return new TokenResposta(jwt.gerar(u.getId()), "Bearer", jwt.getExpiracaoSegundos());
    }
}
