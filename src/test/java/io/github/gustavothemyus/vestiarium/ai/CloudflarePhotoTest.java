package io.github.gustavothemyus.vestiarium.ai;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Fake HTTP server in place of Cloudflare Workers AI. */
class CloudflarePhotoTest {

    private HttpServer server;
    private String base;
    private volatile int status = 200;
    private volatile String response = "";
    private final AtomicReference<String> auth = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", ex -> {
            auth.set(ex.getRequestHeaders().getFirst("Authorization"));
            body.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            path.set(ex.getRequestURI().getPath());
            byte[] b = response.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        server.start();
        base = "http://localhost:" + server.getAddress().getPort() + "/v4";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private CloudflarePhoto cloudflare(String account, String token) {
        return new CloudflarePhoto(account, token, "@cf/modelo", base, JsonMapper.builder().build());
    }

    @Test
    void sendsTheFormAndReadsTheImage() {
        byte[] generated = {1, 2, 3};
        response = "{\"result\":{\"image\":\"" + Base64.getEncoder().encodeToString(generated) + "\"},\"success\":true}";
        var img = cloudflare("conta", "segredo").improve(new byte[] {9, 8}, "image/jpeg", PhotoPrompt.of(null));
        assertArrayEquals(generated, img.bytes());
        assertEquals("Bearer segredo", auth.get());
        assertEquals("/v4/accounts/conta/ai/run/@cf/modelo", path.get());
        assertTrue(body.get().contains("name=\"input_image_0\""));
        assertTrue(body.get().contains("name=\"prompt\""));
        assertTrue(body.get().contains("960"));
    }

    @Test
    void refusalCarriesTheReasonWithoutSecrets() {
        status = 401;
        response = "{\"errors\":[{\"message\":\"token segredo invalid\"}],\"success\":false}";
        var e = assertThrows(BusinessException.class, () -> cloudflare("conta", "segredo").improve(new byte[] {1}, "image/jpeg", PhotoPrompt.of(null)));
        assertTrue(e.getMessage().contains("401"));
        assertTrue(e.getMessage().contains("invalid"));
        assertFalse(e.getMessage().contains("segredo"));
    }

    @Test
    void needsAccountAndTokenToBeOn() {
        assertFalse(cloudflare("conta", " ").active());
        assertFalse(cloudflare("", "segredo").active());
    }

    @Test
    void bigPhotoIsShrunkBelowTheModelLimit() throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1200, 900, BufferedImage.TYPE_INT_RGB), "jpeg", out);
        var small = ImageIO.read(new ByteArrayInputStream(CloudflarePhoto.shrink(out.toByteArray())));
        assertEquals(511, small.getWidth());
        assertEquals(383, small.getHeight());
    }
}
