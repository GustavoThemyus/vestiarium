package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Upload de foto da peca guardada no Postgres (o cliente do Supabase tem teste proprio). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = "vestiarium.storage.supabase-url=")
class FotoIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4, 5, 6};

    private String registrar() throws Exception {
        String email = UUID.randomUUID() + "@teste.com";
        String corpo = mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fernanda\",\"email\":\"" + email + "\",\"senha\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.token");
    }

    private long novaPeca(String token) throws Exception {
        String cats = mvc.perform(get("/catalogos/categorias").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(cats, "$[?(@.nome=='Blusa')].id");
        String corpo = mvc.perform(post("/pecas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categoriaId\":" + ids.get(0) + "}"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(corpo, "$.id")).longValue();
    }

    private ResultActions enviarFoto(String token, long id, byte[] bytes, String tipo) throws Exception {
        return mvc.perform(multipart("/pecas/" + id + "/foto")
                .file(new MockMultipartFile("arquivo", "peca.jpg", tipo, bytes))
                .header("Authorization", "Bearer " + token));
    }

    private String idDa(String url) {
        return url.substring(url.indexOf("/fotos/") + 7);
    }

    private long fotosNoBanco(String url) {
        return jdbc.sql("SELECT count(*) FROM peca_foto WHERE id = :id::uuid").param("id", idDa(url))
                .query(Long.class).single();
    }

    @Test
    void fotoFicaNoBancoESubstituirOuExcluirApagaAAntiga() throws Exception {
        String token = registrar();
        long peca = novaPeca(token);

        String primeira = enviarFoto(token, peca, JPEG, "image/jpeg").andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").isNotEmpty()).andReturn().getResponse().getContentAsString();
        String url1 = JsonPath.read(primeira, "$.fotoUrl");
        // a URL e publica (o navegador carrega em <img> sem token) e fica em cache por um ano
        byte[] servida = mvc.perform(get("/fotos/" + idDa(url1))).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(JPEG, servida);

        String segunda = enviarFoto(token, peca, JPEG, "image/jpeg").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String url2 = JsonPath.read(segunda, "$.fotoUrl");
        assertFalse(url1.equals(url2));
        assertEquals(0, fotosNoBanco(url1), "a foto antiga deve sair do banco");
        assertEquals(1, fotosNoBanco(url2));
        mvc.perform(get("/fotos/" + idDa(url1))).andExpect(status().isNotFound());

        mvc.perform(delete("/pecas/" + peca).header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());
        assertEquals(0, fotosNoBanco(url2), "excluir a peca apaga a foto");
    }

    @Test
    void idDeFotoInvalidoOuInexistenteDa404() throws Exception {
        mvc.perform(get("/fotos/nao-e-uuid")).andExpect(status().isNotFound());
        mvc.perform(get("/fotos/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void recusaArquivoQueNaoEImagemFotoGrandeESemArquivo() throws Exception {
        String token = registrar();
        long peca = novaPeca(token);

        enviarFoto(token, peca, "isto nao e uma imagem".getBytes(), "image/jpeg")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("FOTO_INVALIDA"));
        byte[] grande = new byte[1024 * 1024 + 1];
        System.arraycopy(JPEG, 0, grande, 0, JPEG.length);
        enviarFoto(token, peca, grande, "image/jpeg")
                .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.codigo").value("FOTO_GRANDE"));
        mvc.perform(multipart("/pecas/" + peca + "/foto").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void naoEnviaFotoParaPecaDeOutraConta() throws Exception {
        String dona = registrar();
        String outra = registrar();
        long peca = novaPeca(dona);

        enviarFoto(outra, peca, JPEG, "image/jpeg").andExpect(status().isNotFound());
        mvc.perform(multipart("/pecas/" + peca + "/foto")
                        .file(new MockMultipartFile("arquivo", "x.jpg", "image/jpeg", JPEG)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void saudeResponderSemLogin() throws Exception {
        mvc.perform(get("/saude")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }
}
