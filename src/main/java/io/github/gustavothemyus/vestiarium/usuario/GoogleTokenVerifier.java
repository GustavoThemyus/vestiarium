package io.github.gustavothemyus.vestiarium.usuario;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.ProtectedHeader;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.Key;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Confere o token de identidade que o botao "Entrar com Google" entrega ao navegador: assinatura RS256 com as
 * chaves publicas do Google (guardadas por uma hora), emissor, publico (o ID do cliente deste app) e validade.
 * So aceita chaves RSA, entao um token assinado com HMAC nunca passa.
 */
@Component
public class GoogleTokenVerifier {

    public record Identidade(String sub, String email, boolean emailVerificado, String nome) {
    }

    private static final Set<String> EMISSORES = Set.of("https://accounts.google.com", "accounts.google.com");
    private static final Duration VALIDADE_DAS_CHAVES = Duration.ofHours(1);

    private final String clientId;
    private final String jwksUrl;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private final Map<String, PublicKey> chaves = new HashMap<>();
    private Instant chavesCarregadasEm = Instant.MIN;

    public GoogleTokenVerifier(@Value("${vestiarium.google.client-id:}") String clientId,
                               @Value("${vestiarium.google.jwks-url:https://www.googleapis.com/oauth2/v3/certs}") String jwksUrl,
                               ObjectMapper json) {
        this.clientId = clientId == null ? "" : clientId.trim();
        this.jwksUrl = jwksUrl;
        this.json = json;
    }

    /** O login so existe se o ID do cliente estiver configurado (variavel GOOGLE_CLIENT_ID). */
    public boolean ativo() {
        return !clientId.isEmpty();
    }

    public String clientId() {
        return clientId;
    }

    public Identidade verificar(String idToken) {
        if (!ativo()) {
            throw new NegocioException(HttpStatus.NOT_FOUND, "LOGIN_GOOGLE_INDISPONIVEL",
                    "O login com Google não está ativo", null);
        }
        try {
            Claims c = Jwts.parser()
                    .keyLocator(new LocatorAdapter<Key>() {
                        @Override
                        protected Key locate(ProtectedHeader header) {
                            return chaveDe(header.getKeyId());
                        }
                    })
                    .requireAudience(clientId)
                    .clockSkewSeconds(60)
                    .build().parseSignedClaims(idToken).getPayload();
            if (!EMISSORES.contains(c.getIssuer())) {
                throw new JwtException("emissor inesperado");
            }
            String email = c.get("email", String.class);
            if (email == null || email.isBlank() || c.getSubject() == null) {
                throw new JwtException("token sem e-mail");
            }
            return new Identidade(c.getSubject(), email.trim().toLowerCase(),
                    Boolean.TRUE.equals(c.get("email_verified", Boolean.class)), c.get("name", String.class));
        } catch (JwtException | IllegalArgumentException e) {
            throw new NegocioException(HttpStatus.UNAUTHORIZED, "GOOGLE_TOKEN_INVALIDO",
                    "Não consegui confirmar o login com Google. Tente de novo.", null);
        }
    }

    private synchronized Key chaveDe(String kid) {
        if (kid == null) {
            throw new JwtException("token sem kid");
        }
        boolean velhas = Instant.now().isAfter(chavesCarregadasEm.plus(VALIDADE_DAS_CHAVES));
        if (velhas || !chaves.containsKey(kid)) {
            // chave desconhecida pode ser rotacao do Google: recarrega, mas no maximo uma vez por minuto
            if (velhas || Instant.now().isAfter(chavesCarregadasEm.plusSeconds(60))) {
                carregarChaves();
            }
        }
        PublicKey k = chaves.get(kid);
        if (k == null) {
            throw new JwtException("chave desconhecida");
        }
        return k;
    }

    private void carregarChaves() {
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(jwksUrl)).timeout(Duration.ofSeconds(8)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) {
                throw new JwtException("Google respondeu " + r.statusCode());
            }
            Map<String, PublicKey> novas = new HashMap<>();
            KeyFactory fabrica = KeyFactory.getInstance("RSA");
            for (JsonNode k : json.readTree(r.body()).path("keys")) {
                if (!"RSA".equals(k.path("kty").asText())) {
                    continue;
                }
                BigInteger n = new BigInteger(1, Base64.getUrlDecoder().decode(k.path("n").asText()));
                BigInteger e = new BigInteger(1, Base64.getUrlDecoder().decode(k.path("e").asText()));
                novas.put(k.path("kid").asText(), fabrica.generatePublic(new RSAPublicKeySpec(n, e)));
            }
            chaves.clear();
            chaves.putAll(novas);
            chavesCarregadasEm = Instant.now();
        } catch (JwtException e) {
            throw e;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new JwtException("não consegui buscar as chaves do Google", e);
        }
    }
}
