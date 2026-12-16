package io.github.gustavothemyus.vestiarium.ia;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Servidor HTTP falso no lugar do Gemini: confere o pedido enviado e como cada resposta vira imagem ou erro. */
class GeminiFotoTest {

    private HttpServer servidor;
    private String base;
    private volatile int status = 200;
    private volatile String resposta = "";
    private final AtomicReference<String> chaveRecebida = new AtomicReference<>();
    private final AtomicReference<String> corpoRecebido = new AtomicReference<>();
    private final AtomicReference<String> caminho = new AtomicReference<>();

    @BeforeEach
    void subir() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/", ex -> {
            chaveRecebida.set(ex.getRequestHeaders().getFirst("x-goog-api-key"));
            corpoRecebido.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            caminho.set(ex.getRequestURI().getPath());
            byte[] b = resposta.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        servidor.start();
        base = "http://localhost:" + servidor.getAddress().getPort() + "/v1beta";
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private GeminiFoto gemini(String chave) {
        return new GeminiFoto(chave, "modelo-x", base, JsonMapper.builder().build());
    }

    private static String comImagem(byte[] dados, String campo) {
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"},{\"" + campo + "\":{\"mimeType\":\"image/png\",\"data\":\""
                + Base64.getEncoder().encodeToString(dados) + "\"}}]}}]}";
    }

    @Test
    void enviaFotoEPromptComAChaveNoCabecalhoEDevolveAImagem() {
        byte[] gerada = {1, 2, 3, 4};
        resposta = comImagem(gerada, "inlineData");
        var img = gemini("chave-secreta").melhorar(new byte[] {9, 8, 7}, "image/jpeg");
        assertArrayEquals(gerada, img.dados());
        assertEquals("image/png", img.tipo());
        assertEquals("chave-secreta", chaveRecebida.get());
        assertEquals("/v1beta/models/modelo-x:generateContent", caminho.get());
        String corpo = corpoRecebido.get();
        assertTrue(corpo.contains(Base64.getEncoder().encodeToString(new byte[] {9, 8, 7})));
        assertTrue(corpo.contains("image/jpeg"));
        assertTrue(corpo.contains("white background"));
        assertTrue(corpo.contains("4:5"));
    }

    @Test
    void cotaEsgotadaViraErroClaro() {
        status = 429;
        resposta = "{\"error\":{\"message\":\"quota\"}}";
        var e = assertThrows(NegocioException.class, () -> gemini("k").melhorar(new byte[] {1}, "image/jpeg"));
        assertEquals("IA_COTA_ESGOTADA", e.getCodigo());
        assertEquals(503, e.getStatus().value());
    }

    @Test
    void erroDoServidorERespostaSemImagemNaoEstouram() {
        status = 500;
        assertEquals("IA_ERRO", assertThrows(NegocioException.class, () -> gemini("k").melhorar(new byte[] {1}, "image/png")).getCodigo());
        status = 200;
        resposta = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"não posso\"}]}}]}";
        assertEquals("IA_SEM_IMAGEM", assertThrows(NegocioException.class, () -> gemini("k").melhorar(new byte[] {1}, "image/png")).getCodigo());
    }

    @Test
    void semChaveFicaDesligadoENaoChamaOServico() {
        var g = gemini("  ");
        assertFalse(g.ativo());
        assertEquals("IA_INDISPONIVEL", assertThrows(NegocioException.class, () -> g.melhorar(new byte[] {1}, "image/png")).getCodigo());
        assertEquals(null, caminho.get());
    }
}
