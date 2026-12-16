package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Account data (name, password, profile photo) and real deletion of catalogs and occasions. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = "vestiarium.storage.supabase-url=")
class AccountAndDeletionIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4, 5, 6};

    private String email;

    private String register() throws Exception {
        email = UUID.randomUUID() + "@teste.com";
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fernanda\",\"email\":\"" + email + "\",\"password\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private ResultActions query(String token, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", "Bearer " + token));
    }

    private ResultActions upload(String method, String token, String path, String json) throws Exception {
        var req = method.equals("POST") ? post(path) : put(path);
        return mvc.perform(req.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions deleteAs(String token, String path) throws Exception {
        return mvc.perform(delete(path).header("Authorization", "Bearer " + token));
    }

    private ResultActions uploadPhoto(String token, byte[] bytes) throws Exception {
        return mvc.perform(multipart("/account/photo")
                .file(new MockMultipartFile("file", "eu.jpg", "image/jpeg", bytes))
                .header("Authorization", "Bearer " + token));
    }

    private long idByName(String token, String path, String name) throws Exception {
        String body = query(token, path).andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$[?(@.name=='" + name + "')].id");
        return ids.get(0).longValue();
    }

    private long photosInDatabase(String url) {
        String id = url.substring(url.indexOf("/fotos/") + 7);
        return jdbc.sql("SELECT count(*) FROM peca_foto WHERE id = :id::uuid").param("id", id)
                .query(Long.class).single();
    }

    // ---------- account ----------

    @Test
    void accountShowsRenamesAndChangesPassword() throws Exception {
        String token = register();
        query(token, "/account").andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fernanda")).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.photoUrl").doesNotExist());

        upload("PUT", token, "/account", "{\"name\":\"  Fê  \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fê"));
        upload("PUT", token, "/account", "{\"name\":\" \"}").andExpect(status().isBadRequest());

        upload("PUT", token, "/account/password", "{\"currentPassword\":\"errada123\",\"newPassword\":\"nova12345\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_WRONG"));
        upload("PUT", token, "/account/password", "{\"currentPassword\":\"senha1234\",\"newPassword\":\"curta\"}")
                .andExpect(status().isBadRequest());
        upload("PUT", token, "/account/password", "{\"currentPassword\":\"senha1234\",\"newPassword\":\"nova12345\"}")
                .andExpect(status().isNoContent());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"senha1234\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"nova12345\"}")).andExpect(status().isOk());
    }

    @Test
    void accountRequiresLogin() throws Exception {
        mvc.perform(get("/account")).andExpect(status().isUnauthorized());
    }

    @Test
    void replacingProfilePhotoDeletesOldAndRemoves() throws Exception {
        String token = register();
        String first = uploadPhoto(token, JPEG).andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").isNotEmpty()).andReturn().getResponse().getContentAsString();
        String url1 = JsonPath.read(first, "$.photoUrl");
        assertEquals(1, photosInDatabase(url1));
        mvc.perform(get("/fotos/" + url1.substring(url1.indexOf("/fotos/") + 7))).andExpect(status().isOk());
        query(token, "/account").andExpect(jsonPath("$.photoUrl").value(url1));

        String second = uploadPhoto(token, JPEG).andReturn().getResponse().getContentAsString();
        String url2 = JsonPath.read(second, "$.photoUrl");
        assertFalse(url1.equals(url2));
        assertEquals(0, photosInDatabase(url1), "a foto antiga deve sair do banco");

        mvc.perform(delete("/account/photo").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUrl").doesNotExist());
        assertEquals(0, photosInDatabase(url2));
    }

    @Test
    void profilePhotoRejectsNonImageAndLargeFile() throws Exception {
        String token = register();
        uploadPhoto(token, "nao e imagem".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PHOTO_INVALID"));
        byte[] big = new byte[1024 * 1024 + 1];
        big[0] = (byte) 0xFF; big[1] = (byte) 0xD8; big[2] = (byte) 0xFF;
        uploadPhoto(token, big).andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PHOTO_TOO_LARGE"));
    }

    // ---------- deletion ----------

    @Test
    void deletesUnusedCatalogValueAndBlocksOneInUse() throws Exception {
        String token = register();
        String created = upload("POST", token, "/catalogs/patterns", "{\"name\":\"Bolinhas\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long free = ((Number) JsonPath.read(created, "$.id")).longValue();
        deleteAs(token, "/catalogs/patterns/" + free).andExpect(status().isNoContent());
        String all = query(token, "/catalogs/patterns?includeInactiveOnes=true").andReturn().getResponse().getContentAsString();
        assertTrue(JsonPath.<List<Object>>read(all, "$[?(@.id==" + free + ")]").isEmpty());
        deleteAs(token, "/catalogs/patterns/" + free).andExpect(status().isNotFound());

        // category used by a piece: it blocks and the message says to disable instead
        long blouse = idByName(token, "/catalogs/categories", "Blusa");
        upload("POST", token, "/pieces", "{\"categoryId\":" + blouse + "}").andExpect(status().isCreated());
        deleteAs(token, "/catalogs/categories/" + blouse).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_IN_USE"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Desative")));
        query(token, "/catalogs/categories").andExpect(jsonPath("$[?(@.id==" + blouse + ")]").isNotEmpty());
    }

    @Test
    void deletingColorRemovesItsTastesAndDeletingCategoryClearsBans() throws Exception {
        String token = register();
        long red = idByName(token, "/catalogs/colors", "Vermelho");
        long black = idByName(token, "/catalogs/colors", "Preto");
        String before = query(token, "/preferences/colors").andReturn().getResponse().getContentAsString();
        assertFalse(JsonPath.<List<Object>>read(before, "$.preferences[?(@.colorAId==" + red + " || @.colorBId==" + red + ")]").isEmpty(),
                "o seed registra preto + vermelho como nao combina");
        deleteAs(token, "/catalogs/colors/" + red).andExpect(status().isNoContent());
        String after = query(token, "/preferences/colors").andReturn().getResponse().getContentAsString();
        assertTrue(JsonPath.<List<Object>>read(after, "$.preferences[?(@.colorAId==" + red + " || @.colorBId==" + red + ")]").isEmpty());
        query(token, "/catalogs/colors").andExpect(jsonPath("$[?(@.id==" + black + ")]").isNotEmpty());

        // category banned in an occasion: deleting the category removes the ban instead of failing
        long tshirt = idByName(token, "/catalogs/categories", "Camiseta");
        String occasions = query(token, "/occasions").andReturn().getResponse().getContentAsString();
        assertFalse(JsonPath.<List<Object>>read(occasions, "$[?(@.name=='Escritório')].bannedCategoryIds[?(@==" + tshirt + ")]").isEmpty());
        deleteAs(token, "/catalogs/categories/" + tshirt).andExpect(status().isNoContent());
        String occasionsAfter = query(token, "/occasions").andReturn().getResponse().getContentAsString();
        assertTrue(JsonPath.<List<Object>>read(occasionsAfter, "$[?(@.name=='Escritório')].bannedCategoryIds[?(@==" + tshirt + ")]").isEmpty());
    }

    @Test
    void doesNotDeleteAnotherUsersCatalog() throws Exception {
        String owner = register();
        long pattern = idByName(owner, "/catalogs/patterns", "Floral");
        String other = register();
        deleteAs(other, "/catalogs/patterns/" + pattern).andExpect(status().isNotFound());
        query(owner, "/catalogs/patterns").andExpect(jsonPath("$[?(@.id==" + pattern + ")]").isNotEmpty());
        deleteAs(other, "/catalogs/unknown/1").andExpect(status().isNotFound());
    }

    @Test
    void deletesUnusedOccasionAndBlocksOneInUse() throws Exception {
        String token = register();
        String created = upload("POST", token, "/occasions", "{\"name\":\"Formatura\",\"minimumFormality\":5,"
                + "\"requiresClosedFootwear\":true,\"bannedCategoryIds\":[]}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long graduation = ((Number) JsonPath.read(created, "$.id")).longValue();
        deleteAs(token, "/occasions/" + graduation).andExpect(status().isNoContent());
        deleteAs(token, "/occasions/" + graduation).andExpect(status().isNotFound());

        long home = idByName(token, "/occasions", "Casa");
        long user = jdbc.sql("SELECT id FROM usuario WHERE email = :e").param("e", email).query(Long.class).single();
        long look = jdbc.sql("INSERT INTO look (usuario_id, nome) VALUES (:u, 'Teste') RETURNING id")
                .param("u", user).query(Long.class).single();
        jdbc.sql("INSERT INTO look_ocasiao (look_id, ocasiao_id) VALUES (:l, :o)").param("l", look).param("o", home).update();
        deleteAs(token, "/occasions/" + home).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OCCASION_IN_USE"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Desative")));

        // once the look is deleted, the occasion is free
        jdbc.sql("DELETE FROM look WHERE id = :l").param("l", look).update();
        deleteAs(token, "/occasions/" + home).andExpect(status().isNoContent());
        assertNull(jdbc.sql("SELECT id FROM ocasiao WHERE id = :o").param("o", home).query(Long.class).optional().orElse(null));
    }
}
