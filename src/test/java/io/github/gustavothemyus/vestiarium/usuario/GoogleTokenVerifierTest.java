package io.github.gustavothemyus.vestiarium.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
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

    private HttpServer servidor;
    private String jwksUrl;
    private KeyPair par;
    private final AtomicInteger buscasDeChaves = new AtomicInteger();
    private volatile String kidPublicado = "chave-1";

    @BeforeEach
    void subir() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        par = g.generateKeyPair();
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/certs", ex -> {
            buscasDeChaves.incrementAndGet();
            RSAPublicKey pub = (RSAPublicKey) par.getPublic();
            Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
            String corpo = "{\"keys\":[{\"kty\":\"RSA\",\"alg\":\"RS256\",\"use\":\"sig\",\"kid\":\"" + kidPublicado + "\","
                    + "\"n\":\"" + b64.encodeToString(semSinal(pub.getModulus().toByteArray())) + "\","
                    + "\"e\":\"" + b64.encodeToString(pub.getPublicExponent().toByteArray()) + "\"}]}";
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.close();
        });
        servidor.start();
        jwksUrl = "http://localhost:" + servidor.getAddress().getPort() + "/certs";
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private static byte[] semSinal(byte[] b) {
        return b[0] == 0 ? java.util.Arrays.copyOfRange(b, 1, b.length) : b;
    }

    private GoogleTokenVerifier verificador(String clientId) {
        return new GoogleTokenVerifier(clientId, jwksUrl, JsonMapper.builder().build());
    }

    private String token(String emissor, String publico, long validoPorMs, boolean emailVerificado) {
        return Jwts.builder().header().keyId("chave-1").and()
                .issuer(emissor).audience().add(publico).and().subject("google-sub-123")
                .claim("email", "Fernanda@Exemplo.com").claim("email_verified", emailVerificado).claim("name", "Fernanda")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + validoPorMs))
                .signWith(par.getPrivate(), Jwts.SIG.RS256).compact();
    }

    @Test
    void aceitaTokenValidoEDevolveIdentidadeComEmailEmMinusculas() {
        var id = verificador(CLIENT_ID).verificar(token("https://accounts.google.com", CLIENT_ID, 60_000, true));
        assertEquals("google-sub-123", id.sub());
        assertEquals("fernanda@exemplo.com", id.email());
        assertEquals("Fernanda", id.nome());
        assertTrue(id.emailVerificado());
        assertTrue(verificador(CLIENT_ID).verificar(token("accounts.google.com", CLIENT_ID, 60_000, true)).emailVerificado());
    }

    @Test
    void marcaEmailNaoVerificadoParaOServicoDecidir() {
        assertFalse(verificador(CLIENT_ID).verificar(token("https://accounts.google.com", CLIENT_ID, 60_000, false)).emailVerificado());
    }

    private void recusa(GoogleTokenVerifier v, String token) {
        var e = assertThrows(NegocioException.class, () -> v.verificar(token));
        assertEquals("GOOGLE_TOKEN_INVALIDO", e.getCodigo());
    }

    @Test
    void recusaPublicoDeOutroAppEmissorFalsoETokenVencido() {
        var v = verificador(CLIENT_ID);
        recusa(v, token("https://accounts.google.com", "cliente-de-outro-app", 60_000, true));
        recusa(v, token("https://golpe.example.com", CLIENT_ID, 60_000, true));
        recusa(v, token("https://accounts.google.com", CLIENT_ID, -10 * 60_000, true));
        recusa(v, "isto-nao-e-um-jwt");
    }

    @Test
    void recusaTokenAssinadoComOutraChaveOuComHmac() throws Exception {
        var v = verificador(CLIENT_ID);
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        String deOutraChave = Jwts.builder().header().keyId("chave-1").and().issuer("https://accounts.google.com")
                .audience().add(CLIENT_ID).and().subject("x").claim("email", "a@b.com").claim("email_verified", true)
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(g.generateKeyPair().getPrivate(), Jwts.SIG.RS256).compact();
        recusa(v, deOutraChave);
        // ataque classico: assinar com HMAC usando a chave publica como segredo
        byte[] segredo = par.getPublic().getEncoded();
        String hmac = Jwts.builder().header().keyId("chave-1").and().issuer("https://accounts.google.com")
                .audience().add(CLIENT_ID).and().subject("x").claim("email", "a@b.com").claim("email_verified", true)
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(java.util.Arrays.copyOf(segredo, 64))).compact();
        recusa(v, hmac);
    }

    @Test
    void guardaAsChavesEBuscaDeNovoSoQuandoOKidMuda() {
        var v = verificador(CLIENT_ID);
        String t = token("https://accounts.google.com", CLIENT_ID, 60_000, true);
        v.verificar(t);
        v.verificar(t);
        assertEquals(1, buscasDeChaves.get(), "a segunda conferencia usa as chaves guardadas");
    }

    @Test
    void semClientIdOLoginFicaDesligado() {
        var v = verificador("");
        assertFalse(v.ativo());
        var e = assertThrows(NegocioException.class, () -> v.verificar("qualquer"));
        assertEquals("LOGIN_GOOGLE_INDISPONIVEL", e.getCodigo());
        assertEquals(0, buscasDeChaves.get());
    }
}
