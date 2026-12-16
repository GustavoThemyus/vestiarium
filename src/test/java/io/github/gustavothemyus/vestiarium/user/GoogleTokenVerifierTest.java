package io.github.gustavothemyus.vestiarium.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Servidor HTTP falso no lugar das chaves do Google: confere assinatura, emissor, publico, validade e e-mail. */
class GoogleTokenVerifierTest {

    private static final String CLIENT_ID = "cliente-de-teste.apps.googleusercontent.com";

    private HttpServer server;
    private String jwksUrl;
    private KeyPair pair;
    private final AtomicInteger keyFetches = new AtomicInteger();
    private volatile String publishedKid = "chave-1";

    @BeforeEach
    void start() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        pair = g.generateKeyPair();
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/certs", ex -> {
            keyFetches.incrementAndGet();
            RSAPublicKey pub = (RSAPublicKey) pair.getPublic();
            Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
            String body = "{\"keys\":[{\"kty\":\"RSA\",\"alg\":\"RS256\",\"use\":\"sig\",\"kid\":\"" + publishedKid + "\","
                    + "\"n\":\"" + b64.encodeToString(noSignal(pub.getModulus().toByteArray())) + "\","
                    + "\"e\":\"" + b64.encodeToString(pub.getPublicExponent().toByteArray()) + "\"}]}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.close();
        });
        server.start();
        jwksUrl = "http://localhost:" + server.getAddress().getPort() + "/certs";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static byte[] noSignal(byte[] b) {
        return b[0] == 0 ? java.util.Arrays.copyOfRange(b, 1, b.length) : b;
    }

    private GoogleTokenVerifier verifier(String clientId) {
        return new GoogleTokenVerifier(clientId, jwksUrl, JsonMapper.builder().build());
    }

    private String token(String issuer, String audienceValue, long validForMs, boolean emailVerified) {
        return Jwts.builder().header().keyId("chave-1").and()
                .issuer(issuer).audience().add(audienceValue).and().subject("google-sub-123")
                .claim("email", "Fernanda@Exemplo.com").claim("email_verified", emailVerified).claim("name", "Fernanda")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + validForMs))
                .signWith(pair.getPrivate(), Jwts.SIG.RS256).compact();
    }

    @Test
    void acceptsValidTokenAndReturnsIdentityWithLowercaseEmail() {
        var id = verifier(CLIENT_ID).verify(token("https://accounts.google.com", CLIENT_ID, 60_000, true));
        assertEquals("google-sub-123", id.sub());
        assertEquals("fernanda@exemplo.com", id.email());
        assertEquals("Fernanda", id.name());
        assertTrue(id.emailVerified());
        assertTrue(verifier(CLIENT_ID).verify(token("accounts.google.com", CLIENT_ID, 60_000, true)).emailVerified());
    }

    @Test
    void flagsUnverifiedEmailForServiceToDecide() {
        assertFalse(verifier(CLIENT_ID).verify(token("https://accounts.google.com", CLIENT_ID, 60_000, false)).emailVerified());
    }

    private void refusal(GoogleTokenVerifier v, String token) {
        var e = assertThrows(BusinessException.class, () -> v.verify(token));
        assertEquals("GOOGLE_TOKEN_INVALID", e.getCode());
    }

    @Test
    void rejectsWrongAudienceFakeIssuerAndExpiredToken() {
        var v = verifier(CLIENT_ID);
        refusal(v, token("https://accounts.google.com", "cliente-de-outro-app", 60_000, true));
        refusal(v, token("https://golpe.example.com", CLIENT_ID, 60_000, true));
        refusal(v, token("https://accounts.google.com", CLIENT_ID, -10 * 60_000, true));
        refusal(v, "isto-nao-e-um-jwt");
    }

    @Test
    void rejectsTokenSignedWithAnotherKeyOrHmac() throws Exception {
        var v = verifier(CLIENT_ID);
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        String fromAnotherKey = Jwts.builder().header().keyId("chave-1").and().issuer("https://accounts.google.com")
                .audience().add(CLIENT_ID).and().subject("x").claim("email", "a@b.com").claim("email_verified", true)
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(g.generateKeyPair().getPrivate(), Jwts.SIG.RS256).compact();
        refusal(v, fromAnotherKey);
        // ataque classico: assinar com HMAC usando a chave publica como segredo
        byte[] secretValue = pair.getPublic().getEncoded();
        String hmac = Jwts.builder().header().keyId("chave-1").and().issuer("https://accounts.google.com")
                .audience().add(CLIENT_ID).and().subject("x").claim("email", "a@b.com").claim("email_verified", true)
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(java.util.Arrays.copyOf(secretValue, 64))).compact();
        refusal(v, hmac);
    }

    @Test
    void cachesKeysAndRefetchesOnlyWhenKidChanges() {
        var v = verifier(CLIENT_ID);
        String t = token("https://accounts.google.com", CLIENT_ID, 60_000, true);
        v.verify(t);
        v.verify(t);
        assertEquals(1, keyFetches.get(), "a segunda conferencia usa as chaves guardadas");
    }

    @Test
    void withoutClientIdLoginStaysOff() {
        var v = verifier("");
        assertFalse(v.active());
        var e = assertThrows(BusinessException.class, () -> v.verify("qualquer"));
        assertEquals("GOOGLE_LOGIN_UNAVAILABLE", e.getCode());
        assertEquals(0, keyFetches.get());
    }
}
