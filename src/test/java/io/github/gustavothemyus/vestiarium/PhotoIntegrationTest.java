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

/** Upload of a piece photo stored in Postgres (the Supabase client has its own test). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = "vestiarium.storage.supabase-url=")
class PhotoIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4, 5, 6};

    private String register() throws Exception {
        String email = UUID.randomUUID() + "@teste.com";
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fernanda\",\"email\":\"" + email + "\",\"password\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private long newPiece(String token) throws Exception {
        String cats = mvc.perform(get("/catalogs/categories").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(cats, "$[?(@.name=='Blusa')].id");
        String body = mvc.perform(post("/pieces").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categoryId\":" + ids.get(0) + "}"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions uploadPhoto(String token, long id, byte[] bytes, String type) throws Exception {
        return mvc.perform(multipart("/pieces/" + id + "/photo")
                .file(new MockMultipartFile("file", "peca.jpg", type, bytes))
                .header("Authorization", "Bearer " + token));
    }

    private String idOfThe(String url) {
        return url.substring(url.indexOf("/fotos/") + 7);
    }

    private long photosInDatabase(String url) {
        return jdbc.sql("SELECT count(*) FROM peca_foto WHERE id = :id::uuid").param("id", idOfThe(url))
                .query(Long.class).single();
    }

    @Test
    void photoStaysInDatabaseAndReplaceOrDeleteDropsOld() throws Exception {
        String token = register();
        long piece = newPiece(token);

        String first = uploadPhoto(token, piece, JPEG, "image/jpeg").andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").isNotEmpty()).andReturn().getResponse().getContentAsString();
        String url1 = JsonPath.read(first, "$.photoUrl");
        // the URL is public (the browser loads it in <img> without a token) and cached for a year
        byte[] served = mvc.perform(get("/fotos/" + idOfThe(url1))).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(JPEG, served);

        String second = uploadPhoto(token, piece, JPEG, "image/jpeg").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String url2 = JsonPath.read(second, "$.photoUrl");
        assertFalse(url1.equals(url2));
        assertEquals(0, photosInDatabase(url1), "a foto antiga deve sair do banco");
        assertEquals(1, photosInDatabase(url2));
        mvc.perform(get("/fotos/" + idOfThe(url1))).andExpect(status().isNotFound());

        mvc.perform(delete("/pieces/" + piece).header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());
        assertEquals(0, photosInDatabase(url2), "excluir a peca apaga a foto");
    }

    @Test
    void invalidOrMissingPhotoIdGives404() throws Exception {
        mvc.perform(get("/fotos/nao-e-uuid")).andExpect(status().isNotFound());
        mvc.perform(get("/fotos/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void rejectsNonImageLargeAndMissingFile() throws Exception {
        String token = register();
        long piece = newPiece(token);

        uploadPhoto(token, piece, "isto nao e uma imagem".getBytes(), "image/jpeg")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PHOTO_INVALID"));
        byte[] big = new byte[1024 * 1024 + 1];
        System.arraycopy(JPEG, 0, big, 0, JPEG.length);
        uploadPhoto(token, piece, big, "image/jpeg")
                .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.code").value("PHOTO_TOO_LARGE"));
        mvc.perform(multipart("/pieces/" + piece + "/photo").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void doesNotUploadPhotoToAnotherAccountsPiece() throws Exception {
        String owner = register();
        String other = register();
        long piece = newPiece(owner);

        uploadPhoto(other, piece, JPEG, "image/jpeg").andExpect(status().isNotFound());
        mvc.perform(multipart("/pieces/" + piece + "/photo")
                        .file(new MockMultipartFile("file", "x.jpg", "image/jpeg", JPEG)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthRespondsWithoutLogin() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }
}
