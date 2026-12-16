package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.user.GoogleTokenVerifier;
import io.github.gustavothemyus.vestiarium.user.GoogleTokenVerifier.Identity;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Google sign-in with the token verifier replaced by a fake (the real check has its own test). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = "vestiarium.google.client-id=cliente-de-teste")
class GoogleLoginIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @MockitoBean
    GoogleTokenVerifier google;

    private ResultActions signIn(String credential) throws Exception {
        return mvc.perform(post("/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"" + credential + "\"}"));
    }

    private void googleSays(String sub, String email, boolean verified, String name) {
        when(google.active()).thenReturn(true);
        doReturn(new Identity(sub, email, verified, name)).when(google).verify(any());
    }

    private String token(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.token");
    }

    private long users(String email) {
        return jdbc.sql("SELECT count(*) FROM usuario WHERE email = :e").param("e", email).query(Long.class).single();
    }

    @Test
    void configShowsClientIdWhenLoginIsActive() throws Exception {
        when(google.active()).thenReturn(true);
        when(google.clientId()).thenReturn("cliente-de-teste");
        mvc.perform(get("/auth/google/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.clientId").value("cliente-de-teste"));
    }

    @Test
    void newAccountIsSeededWithoutPasswordAndSetsOneLater() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        googleSays("sub-" + UUID.randomUUID(), email, true, "Fernanda Google");
        String t1 = token(signIn("tok").andExpect(status().isOk()));

        mvc.perform(get("/account").header("Authorization", "Bearer " + t1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fernanda Google")).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.hasPassword").value(false)).andExpect(jsonPath("$.google").value(true));
        // the catalog seed runs as in a normal registration
        mvc.perform(get("/catalogs/categories").header("Authorization", "Bearer " + t1))
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThan(5)));

        // nobody knows the random password: signing in with e-mail and password only after setting one
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"qualquer-coisa\"}")).andExpect(status().isUnauthorized());
        mvc.perform(put("/account/password").header("Authorization", "Bearer " + t1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"newPassword\":\"minha-senha-1\"}")).andExpect(status().isNoContent());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"minha-senha-1\"}")).andExpect(status().isOk());
        mvc.perform(get("/account").header("Authorization", "Bearer " + t1)).andExpect(jsonPath("$.hasPassword").value(true));
        // now that there is a password, changing it requires the current one
        mvc.perform(put("/account/password").header("Authorization", "Bearer " + t1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"newPassword\":\"outra-senha-22\"}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_WRONG"));
    }

    @Test
    void signingInAgainReusesTheAccount() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        googleSays("sub-" + UUID.randomUUID(), email, true, "Ana");
        signIn("a").andExpect(status().isOk());
        signIn("b").andExpect(status().isOk());
        assertEquals(1, users(email));
    }

    @Test
    void existingPasswordAccountIsLinkedNotDuplicated() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bia\",\"email\":\"" + email + "\",\"password\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        String oldToken = JsonPath.read(body, "$.token");
        mvc.perform(post("/pieces").header("Authorization", "Bearer " + oldToken).contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + firstCategory(oldToken) + "}")).andExpect(status().isCreated());

        googleSays("sub-" + UUID.randomUUID(), email, true, "Bia do Google");
        String t = token(signIn("x").andExpect(status().isOk()));
        assertEquals(1, users(email));
        // it is the same account: it keeps the piece, the name and the old password
        mvc.perform(get("/pieces").header("Authorization", "Bearer " + t)).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/account").header("Authorization", "Bearer " + t)).andExpect(jsonPath("$.name").value("Bia"))
                .andExpect(jsonPath("$.hasPassword").value(true)).andExpect(jsonPath("$.google").value(true));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"senha1234\"}")).andExpect(status().isOk());
    }

    private long firstCategory(String token) throws Exception {
        String c = mvc.perform(get("/catalogs/categories").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(c, "$[0].id")).longValue();
    }

    @Test
    void rejectsUnverifiedEmailInvalidTokenAndSecondGoogleAccount() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        googleSays("sub-" + UUID.randomUUID(), email, false, "Carla");
        signIn("x").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("GOOGLE_EMAIL_NOT_VERIFIED"));
        assertEquals(0, users(email));

        when(google.verify(any())).thenThrow(new BusinessException(HttpStatus.UNAUTHORIZED, "GOOGLE_TOKEN_INVALID", "ruim", null));
        signIn("falso").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("GOOGLE_TOKEN_INVALID"));
        mvc.perform(post("/auth/google").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());

        googleSays("sub-primeiro", email, true, "Carla");
        signIn("a").andExpect(status().isOk());
        googleSays("sub-segundo", email, true, "Carla");
        signIn("b").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GOOGLE_DIFFERENT_ACCOUNT"));
    }
}
