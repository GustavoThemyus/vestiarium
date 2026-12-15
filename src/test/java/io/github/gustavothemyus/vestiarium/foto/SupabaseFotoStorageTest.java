package io.github.gustavothemyus.vestiarium.foto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Servidor HTTP falso no lugar do Supabase: confere caminho, chave e tipo enviados. */
class SupabaseFotoStorageTest {

    private HttpServer servidor;
    private String base;
    private final List<String> chamadas = new ArrayList<>();
    private int statusDaResposta = 200;

    @BeforeEach
    void subir() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/", ex -> {
            chamadas.add(ex.getRequestMethod() + " " + ex.getRequestURI().getPath()
                    + " auth=" + ex.getRequestHeaders().getFirst("Authorization")
                    + " apikey=" + ex.getRequestHeaders().getFirst("apikey")
                    + " tipo=" + ex.getRequestHeaders().getFirst("Content-Type")
                    + " tamanho=" + ex.getRequestBody().readAllBytes().length);
            byte[] corpo = "{}".getBytes();
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(statusDaResposta, corpo.length);
            ex.getResponseBody().write(corpo);
            ex.close();
        });
        servidor.start();
        base = "http://localhost:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    @Test
    void enviaComChaveDeServicoEDevolveUrlPublica() {
        var storage = new SupabaseFotoStorage(base + "/", "chave-secreta", "pecas");

        String url = storage.enviar(7L, new byte[]{1, 2, 3}, "image/jpeg");

        String caminho = url.substring((base + "/storage/v1/object/public/pecas/").length());
        assertTrue(caminho.matches("7/[0-9a-f-]{36}\\.jpg"), caminho);
        assertEquals("POST /storage/v1/object/pecas/" + caminho + " auth=Bearer chave-secreta apikey=chave-secreta "
                + "tipo=image/jpeg tamanho=3", chamadas.get(0));
    }

    @Test
    void removeSomenteFotoDoProprioBucket() {
        var storage = new SupabaseFotoStorage(base, "k", "pecas");

        storage.remover(base + "/storage/v1/object/public/pecas/7/abc.jpg");
        storage.remover("https://outro-site.com/foto.jpg");
        storage.remover(null);

        assertEquals(1, chamadas.size());
        assertEquals(true, chamadas.get(0).startsWith("DELETE /storage/v1/object/pecas/7/abc.jpg"));
    }

    @Test
    void falhaDoSupabaseViraErroCompreensivelEFalhaAoApagarNaoDerruba() {
        var storage = new SupabaseFotoStorage(base, "k", "pecas");
        statusDaResposta = 500;

        var e = assertThrows(NegocioException.class, () -> storage.enviar(7L, new byte[]{1}, "image/jpeg"));
        assertEquals("FOTO_FALHOU", e.getCodigo());
        storage.remover(base + "/storage/v1/object/public/pecas/7/a.jpg"); // nao lanca
    }
}
