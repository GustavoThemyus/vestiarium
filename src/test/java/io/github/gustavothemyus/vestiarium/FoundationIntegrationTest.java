package io.github.gustavothemyus.vestiarium;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class FoundationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    private String register(String email) throws Exception {
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fernanda\",\"email\":\"" + email + "\",\"password\":\"senha1234\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void piecesRequireToken() throws Exception {
        mvc.perform(get("/pieces")).andExpect(status().isUnauthorized());
    }

    @Test
    void registerAndLoginReturnsEmptyList() throws Exception {
        String token = register("a@teste.com");
        mvc.perform(get("/pieces").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@teste.com\",\"password\":\"senha1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());
    }

    @Test
    void duplicateEmailReturnsStandardError() throws Exception {
        register("dup@teste.com");
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"email\":\"dup@teste.com\",\"password\":\"senha1234\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_IN_USE"))
                .andExpect(jsonPath("$.field").value("email"))
                .andExpect(jsonPath("$.message").value("E-mail já cadastrado"));
    }

    @Test
    void errorMessagesFollowAcceptLanguage() throws Exception {
        register("lang@teste.com");
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).header("Accept-Language", "en")
                        .content("{\"name\":\"X\",\"email\":\"lang@teste.com\",\"password\":\"senha1234\"}"))
                .andExpect(jsonPath("$.message").value("E-mail already registered"));
    }

    @Test
    void wrongPasswordGives401() throws Exception {
        register("b@teste.com");
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"b@teste.com\",\"password\":\"errada123\"}"))
                .andExpect(status().isUnauthorized());
    }
}
