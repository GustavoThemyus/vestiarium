package io.github.gustavothemyus.vestiarium.usuario;

import io.github.gustavothemyus.vestiarium.catalogo.SeedInicialService;
import io.github.gustavothemyus.vestiarium.config.JwtService;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import io.github.gustavothemyus.vestiarium.usuario.AuthDtos.*;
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

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder, JwtService jwt,
                       SeedInicialService seed) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.jwt = jwt;
        this.seed = seed;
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

    private TokenResposta token(Usuario u) {
        return new TokenResposta(jwt.gerar(u.getId()), "Bearer", jwt.getExpiracaoSegundos());
    }
}
