package io.github.gustavothemyus.vestiarium.user;

import io.github.gustavothemyus.vestiarium.catalog.InitialSeedService;
import io.github.gustavothemyus.vestiarium.config.JwtService;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.user.AuthDtos.*;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final InitialSeedService seed;
    private final GoogleTokenVerifier google;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       InitialSeedService seed, GoogleTokenVerifier google) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.seed = seed;
        this.google = google;
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_IN_USE", "E-mail já cadastrado", "email");
        }
        User u = users.save(new User(email, encoder.encode(req.password()), req.name().trim()));
        seed.createFor(u.getId()); // catalogos iniciais e preferencias de cor, na mesma transacao
        return token(u);
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest req) {
        User u = users.findByEmail(req.email().trim().toLowerCase())
                .filter(x -> encoder.matches(req.password(), x.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED,
                        "CREDENCIAIS_INVALIDAS", "E-mail ou senha incorretos", null));
        return token(u);
    }

    /**
     * Entra (ou cria a conta) com o token de identidade do Google. O e-mail verificado liga ao cadastro que ja
     * existir; depois da primeira vez a conta e achada pelo "sub", que nao muda nem se o e-mail mudar.
     */
    @Transactional
    public TokenResponse signInWithGoogle(String credential) {
        var id = google.verify(credential);
        if (!id.emailVerified()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "GOOGLE_EMAIL_NOT_VERIFIED",
                    "O Google ainda não verificou este e-mail", null);
        }
        User u = users.findByGoogleSub(id.sub()).orElse(null);
        if (u == null) {
            u = users.findByEmail(id.email()).orElse(null);
            if (u != null) {
                if (u.getGoogleSub() != null) { // o e-mail ja esta ligado a outra conta Google
                    throw new BusinessException(HttpStatus.CONFLICT, "GOOGLE_DIFFERENT_ACCOUNT",
                            "Este e-mail já está ligado a outra conta do Google", null);
                }
                u.linkGoogle(id.sub());
            } else {
                String name = id.name() == null || id.name().isBlank() ? id.email().substring(0, id.email().indexOf('@')) : id.name().trim();
                u = users.save(User.fromGoogle(id.email(), encoder.encode(UUID.randomUUID().toString()), name, id.sub()));
                seed.createFor(u.getId());
            }
        }
        return token(u);
    }

    public GoogleConfigResponse googleConfigValue() {
        return new GoogleConfigResponse(google.active() ? google.clientId() : null);
    }

    private TokenResponse token(User u) {
        return new TokenResponse(jwt.generate(u.getId()), "Bearer", jwt.getExpirySeconds());
    }
}
