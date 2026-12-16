package io.github.gustavothemyus.vestiarium.ai;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fake HTTP server in place of Gemini: checks the request sent and how each response becomes an image or an
 * error.
 */
class GeminiPhotoTest {

    private HttpServer server;
    private String base;
    private volatile int status = 200;
    private volatile String response = "";
    private final AtomicReference<String> receivedKey = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", ex -> {
            receivedKey.set(ex.getRequestHeaders().getFirst("x-goog-api-key"));
            receivedBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            path.set(ex.getRequestURI().getPath());
            byte[] b = response.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        server.start();
        base = "http://localhost:" + server.getAddress().getPort() + "/v1beta";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private GeminiPhoto gemini(String key) {
        return new GeminiPhoto(key, "modelo-x", base, JsonMapper.builder().build());
    }

    private static String withImage(byte[] bytes, String field) {
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"},{\"" + field + "\":{\"mimeType\":\"image/png\",\"data\":\""
                + Base64.getEncoder().encodeToString(bytes) + "\"}}]}}]}";
    }

    @Test
    void sendsPhotoAndPromptWithKeyHeaderAndReturnsImage() {
        byte[] generated = {1, 2, 3, 4};
        response = withImage(generated, "inlineData");
        var img = gemini("chave-secreta").improve(new byte[] {9, 8, 7}, "image/jpeg", PhotoPrompt.of(null));
        assertArrayEquals(generated, img.bytes());
        assertEquals("image/png", img.type());
        assertEquals("chave-secreta", receivedKey.get());
        assertEquals("/v1beta/models/modelo-x:generateContent", path.get());
        String body = receivedBody.get();
        assertTrue(body.contains(Base64.getEncoder().encodeToString(new byte[] {9, 8, 7})));
        assertTrue(body.contains("image/jpeg"));
        assertTrue(body.contains("white background"));
        assertTrue(body.contains("4:5"));
    }

    @Test
    void exhaustedQuotaBecomesClearError() {
        status = 429;
        response = "{\"error\":{\"message\":\"quota\"}}";
        var e = assertThrows(BusinessException.class, () -> gemini("k").improve(new byte[] {1}, "image/jpeg", PhotoPrompt.of(null)));
        assertEquals("AI_QUOTA_EXHAUSTED", e.getCode());
        assertEquals(503, e.getStatus().value());
    }

    @Test
    void refusalCarriesGoogleReasonWithoutTheKey() {
        status = 400;
        response = "{\"error\":{\"message\":\"API key chave-secreta not valid\"}}";
        var e = assertThrows(BusinessException.class, () -> gemini("chave-secreta").improve(new byte[] {1}, "image/jpeg", PhotoPrompt.of(null)));
        assertTrue(e.getMessage().contains("400"));
        assertTrue(e.getMessage().contains("not valid"));
        assertFalse(e.getMessage().contains("chave-secreta"));
    }

    @Test
    void serverErrorAndImagelessReplyDoNotCrash() {
        status = 500;
        assertEquals("AI_ERROR", assertThrows(BusinessException.class, () -> gemini("k").improve(new byte[] {1}, "image/png", PhotoPrompt.of(null))).getCode());
        status = 200;
        response = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"não posso\"}]}}]}";
        assertEquals("AI_NO_IMAGE", assertThrows(BusinessException.class, () -> gemini("k").improve(new byte[] {1}, "image/png", PhotoPrompt.of(null))).getCode());
    }

    @Test
    void withoutKeyStaysOffAndDoesNotCall() {
        var g = gemini("  ");
        assertFalse(g.active());
        assertEquals("AI_UNAVAILABLE", assertThrows(BusinessException.class, () -> g.improve(new byte[] {1}, "image/png", PhotoPrompt.of(null))).getCode());
        assertEquals(null, path.get());
    }
}
