package io.github.gustavothemyus.vestiarium.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey chave;
    private final Duration expiracao;

    public JwtService(@Value("${vestiarium.jwt.secret}") String secret,
                      @Value("${vestiarium.jwt.expiracao-minutos}") long minutos) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("vestiarium.jwt.secret precisa ter ao menos 32 caracteres");
        }
        this.chave = Keys.hmacShaKeyFor(bytes);
        this.expiracao = Duration.ofMinutes(minutos);
    }

    public String gerar(Long usuarioId) {
        Date agora = new Date();
        return Jwts.builder()
                .subject(String.valueOf(usuarioId))
                .issuedAt(agora)
                .expiration(new Date(agora.getTime() + expiracao.toMillis()))
                .signWith(chave)
                .compact();
    }

    /** Devolve o id do usuario ou null se o token for invalido/expirado. */
    public Long validar(String token) {
        try {
            Claims c = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
            return Long.valueOf(c.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    public long getExpiracaoSegundos() {
        return expiracao.toSeconds();
    }
}
