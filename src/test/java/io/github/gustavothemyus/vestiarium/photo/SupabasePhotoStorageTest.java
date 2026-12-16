package io.github.gustavothemyus.vestiarium.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Servidor HTTP falso no lugar do Supabase: confere caminho, chave e tipo enviados. */
class SupabasePhotoStorageTest {

    private HttpServer server;
    private String base;
    private final List<String> calls = new ArrayList<>();
    private int responseStatusValue = 200;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", ex -> {
            calls.add(ex.getRequestMethod() + " " + ex.getRequestURI().getPath()
                    + " auth=" + ex.getRequestHeaders().getFirst("Authorization")
                    + " apikey=" + ex.getRequestHeaders().getFirst("apikey")
                    + " tipo=" + ex.getRequestHeaders().getFirst("Content-Type")
                    + " tamanho=" + ex.getRequestBody().readAllBytes().length);
            byte[] body = "{}".getBytes();
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(responseStatusValue, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        base = "http://localhost:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void sendsWithServiceKeyAndReturnsPublicUrl() {
        var storage = new SupabasePhotoStorage(base + "/", "chave-secreta", "pecas");

        String url = storage.upload(7L, new byte[]{1, 2, 3}, "image/jpeg");

        String path = url.substring((base + "/storage/v1/object/public/pecas/").length());
        assertTrue(path.matches("7/[0-9a-f-]{36}\\.jpg"), path);
        assertEquals("POST /storage/v1/object/pecas/" + path + " auth=Bearer chave-secreta apikey=chave-secreta "
                + "tipo=image/jpeg tamanho=3", calls.get(0));
    }

    @Test
    void removesOnlyPhotosFromOwnBucket() {
        var storage = new SupabasePhotoStorage(base, "k", "pecas");

        storage.removeItem(base + "/storage/v1/object/public/pecas/7/abc.jpg");
        storage.removeItem("https://outro-site.com/foto.jpg");
        storage.removeItem(null);

        assertEquals(1, calls.size());
        assertEquals(true, calls.get(0).startsWith("DELETE /storage/v1/object/pecas/7/abc.jpg"));
    }

    @Test
    void supabaseFailureIsReadableAndDeleteFailureIsHarmless() {
        var storage = new SupabasePhotoStorage(base, "k", "pecas");
        responseStatusValue = 500;

        var e = assertThrows(BusinessException.class, () -> storage.upload(7L, new byte[]{1}, "image/jpeg"));
        assertEquals("PHOTO_FAILED", e.getCode());
        storage.removeItem(base + "/storage/v1/object/public/pecas/7/a.jpg"); // nao lanca
    }
}
