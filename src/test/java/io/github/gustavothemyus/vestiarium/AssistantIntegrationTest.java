package io.github.gustavothemyus.vestiarium;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.gustavothemyus.vestiarium.ai.GeminiText;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

/** Text AI: only the person's own catalog values and pieces go through (Gemini is replaced by a double). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AssistantIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @MockitoBean
    GeminiText gemini;

    private String newToken() throws Exception {
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ia\",\"email\":\"" + UUID.randomUUID() + "@ia.test\",\"password\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    @Test
    void pieceSuggestionMapsKnownValuesAndDropsTheRest() throws Exception {
        String t = newToken();
        when(gemini.ask(anyString(), any(), eq("image/jpeg"), any())).thenReturn(json.readTree(
                "{\"category\":\"Blusa\",\"primaryColor\":\"Azul\",\"fabric\":\"Inexistente\",\"formality\":9,\"thermalBand\":3,\"name\":\"Blusa azul\"}"));
        mvc.perform(multipart("/ai/assistant/piece").file(new MockMultipartFile("file", "p.jpg", "image/jpeg", new byte[] {1}))
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").isNumber())
                .andExpect(jsonPath("$.slot").value("TOPO"))
                .andExpect(jsonPath("$.primaryColorId").isNumber())
                .andExpect(jsonPath("$.fabricId").doesNotExist())
                .andExpect(jsonPath("$.formality").doesNotExist())
                .andExpect(jsonPath("$.thermalBand").value(3))
                .andExpect(jsonPath("$.name").value("Blusa azul"));
    }

    @Test
    void anotherPersonsPieceAndEmptyWardrobeAreRefused() throws Exception {
        String t = newToken();
        mvc.perform(post("/ai/assistant/look-names").contentType(MediaType.APPLICATION_JSON).content("{\"pieceIds\":[999999]}")
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isNotFound());
        mvc.perform(post("/ai/assistant/day/2030-01-01").header("Authorization", "Bearer " + t))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_LOOKS"));
        mvc.perform(post("/ai/assistant/week").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reminders[0]").value("Nenhum look agendado nos próximos 7 dias."));
        mvc.perform(post("/ai/assistant/week")).andExpect(status().isUnauthorized());
    }
}
