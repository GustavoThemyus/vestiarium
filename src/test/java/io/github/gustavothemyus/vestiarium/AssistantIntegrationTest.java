package io.github.gustavothemyus.vestiarium;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.gustavothemyus.vestiarium.ai.GeminiText;
import java.util.UUID;
import org.mockito.ArgumentCaptor;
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

    private long newPiece(String t, String slot) throws Exception {
        String cats = mvc.perform(get("/catalogs/categories").header("Authorization", "Bearer " + t)).andReturn().getResponse().getContentAsString();
        java.util.List<Number> ids = JsonPath.read(cats, "$[?(@.defaultSlot=='" + slot + "')].id");
        long category = ids.getFirst().longValue();
        String body = mvc.perform(post("/pieces").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":" + category + ",\"slot\":\"" + slot + "\",\"name\":\"Peca " + slot + "\"}")
                        .header("Authorization", "Bearer " + t)).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void chat(String t, String message) throws Exception {
        mvc.perform(post("/ai/assistant/taste/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[{\"role\":\"user\",\"text\":\"" + message + "\"}]}")
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isOk());
    }

    @Test
    void trainingChatSavesNotesAndForgetsWhatThePersonTookBack() throws Exception {
        String t = newToken();
        when(gemini.ask(anyString(), any())).thenReturn(json.readTree(
                "{\"reply\":\"E cores?\",\"learn\":[\"Gosta de roupas largas\",\"gosta de roupas largas!\",\"Evita amarelo\"]}"));
        mvc.perform(post("/ai/assistant/taste/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[{\"role\":\"user\",\"text\":\"Gosto de roupa larga e odeio amarelo\"}]}")
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("E cores?"))
                .andExpect(jsonPath("$.notes.length()").value(2))
                .andExpect(jsonPath("$.notes[0].text").value("Gosta de roupas largas"));

        String notes = mvc.perform(get("/ai/assistant/taste").header("Authorization", "Bearer " + t)).andReturn().getResponse().getContentAsString();
        long first = ((Number) JsonPath.read(notes, "$.notes[0].id")).longValue();
        long second = ((Number) JsonPath.read(notes, "$.notes[1].id")).longValue();
        when(gemini.ask(anyString(), any())).thenReturn(json.readTree(
                "{\"reply\":\"Anotado.\",\"forget\":[\"" + first + "\",\"999999\"]}"));
        chat(t, "Na verdade nao gosto de roupa larga");
        mvc.perform(get("/ai/assistant/taste").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.notes.length()").value(1)).andExpect(jsonPath("$.notes[0].id").value(second));

        mvc.perform(delete("/ai/assistant/taste/" + second).header("Authorization", "Bearer " + t)).andExpect(status().isNoContent());
        mvc.perform(delete("/ai/assistant/taste/" + second).header("Authorization", "Bearer " + t)).andExpect(status().isNotFound());
    }

    @Test
    void chatNeedsAPersonMessageAndNotesAreNotSharedBetweenPeople() throws Exception {
        String t = newToken();
        String other = newToken();
        mvc.perform(post("/ai/assistant/taste/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[{\"role\":\"ai\",\"text\":\"Oi\"}]}").header("Authorization", "Bearer " + t))
                .andExpect(status().isBadRequest());
        when(gemini.ask(anyString(), any())).thenReturn(json.readTree("{\"reply\":\"Ok\",\"learn\":[\"Gosta de azul\"]}"));
        chat(t, "Gosto de azul");
        String notes = mvc.perform(get("/ai/assistant/taste").header("Authorization", "Bearer " + t)).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(notes, "$.notes[0].id")).longValue();
        mvc.perform(get("/ai/assistant/taste").header("Authorization", "Bearer " + other)).andExpect(jsonPath("$.notes.length()").value(0));
        mvc.perform(delete("/ai/assistant/taste/" + id).header("Authorization", "Bearer " + other)).andExpect(status().isNotFound());
        mvc.perform(delete("/ai/assistant/taste").header("Authorization", "Bearer " + t)).andExpect(status().isNoContent());
        mvc.perform(get("/ai/assistant/taste").header("Authorization", "Bearer " + t)).andExpect(jsonPath("$.notes.length()").value(0));
    }

    @Test
    void rankingNeedsTasteThenReordersOnlyWhatWasProposed() throws Exception {
        String t = newToken();
        long top = newPiece(t, "TOPO");
        long bottom = newPiece(t, "BASE");
        String body = "{\"looks\":[[" + top + "],[" + bottom + "]]}";
        mvc.perform(post("/ai/assistant/rank").contentType(MediaType.APPLICATION_JSON).content(body).header("Authorization", "Bearer " + t))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_TASTE"));

        when(gemini.ask(anyString(), any())).thenReturn(json.readTree("{\"reply\":\"Ok\",\"learn\":[\"Prefere visual neutro\"]}"));
        chat(t, "Prefiro neutro");
        when(gemini.ask(anyString(), any())).thenReturn(json.readTree(
                "{\"ranking\":[{\"index\":\"1\",\"reason\":\"Mais neutro\"},{\"index\":\"1\",\"reason\":\"repetido\"},{\"index\":\"7\",\"reason\":\"nao existe\"}]}"));
        mvc.perform(post("/ai/assistant/rank").contentType(MediaType.APPLICATION_JSON).content(body).header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.length()").value(2))
                .andExpect(jsonPath("$.order[0].index").value(1))
                .andExpect(jsonPath("$.order[0].reason").value("Mais neutro"))
                .andExpect(jsonPath("$.order[1].index").value(0))
                .andExpect(jsonPath("$.order[1].reason").value(""));
        mvc.perform(post("/ai/assistant/rank").contentType(MediaType.APPLICATION_JSON).content("{\"looks\":[[999999]]}")
                        .header("Authorization", "Bearer " + t)).andExpect(status().isNotFound());
    }

    @Test
    void whatThePersonTaughtGoesIntoTheTipPrompt() throws Exception {
        String t = newToken();
        long top = newPiece(t, "TOPO");
        long bottom = newPiece(t, "BASE");
        long shoes = newPiece(t, "CALCADO");
        String look = mvc.perform(post("/looks").contentType(MediaType.APPLICATION_JSON).content("{\"pieceIds\":[" + top + "," + bottom + "," + shoes + "]}")
                .header("Authorization", "Bearer " + t)).andReturn().getResponse().getContentAsString();
        long lookId = ((Number) JsonPath.read(look, "$.id")).longValue();
        when(gemini.ask(anyString(), any())).thenReturn(json.readTree("{\"reply\":\"Ok\",\"learn\":[\"Nunca usa salto alto\"]}"));
        chat(t, "Nunca uso salto alto");
        when(gemini.ask(anyString(), any())).thenReturn(json.readTree("{\"tip\":\"Dica\"}"));
        mvc.perform(post("/ai/assistant/look-tip/" + lookId).header("Authorization", "Bearer " + t)).andExpect(status().isOk());
        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(gemini, org.mockito.Mockito.atLeastOnce()).ask(prompt.capture(), any());
        org.junit.jupiter.api.Assertions.assertTrue(prompt.getAllValues().stream().anyMatch(p -> p.contains("Nunca usa salto alto") && p.contains("personal stylist")));
    }

    private long newLook(String t) throws Exception {
        long top = newPiece(t, "TOPO");
        long bottom = newPiece(t, "BASE");
        long shoes = newPiece(t, "CALCADO");
        String look = mvc.perform(post("/looks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pieceIds\":[" + top + "," + bottom + "," + shoes + "]}")
                .header("Authorization", "Bearer " + t)).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(look, "$.id")).longValue();
    }

    @Test
    void theDayPickAndTheWeekRemindersReceiveTheForecastWhenSent() throws Exception {
        String t = newToken();
        long look = newLook(t);
        String day = java.time.LocalDate.now().plusDays(2).toString();
        mvc.perform(put("/schedule/" + day).contentType(MediaType.APPLICATION_JSON).content("{\"lookId\":" + look + "}")
                .header("Authorization", "Bearer " + t)).andExpect(status().isOk());

        when(gemini.ask(anyString(), any())).thenReturn(json.readTree("{\"lookId\":\"" + look + "\",\"reason\":\"Ok\"}"));
        mvc.perform(post("/ai/assistant/day/" + day + "?maxTemp=31.4&minTemp=19").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lookId").value(look));
        mvc.perform(post("/ai/assistant/day/" + day + "?maxTemp=900").header("Authorization", "Bearer " + t)).andExpect(status().isOk());

        when(gemini.ask(anyString(), any())).thenReturn(json.readTree("{\"reminders\":[]}"));
        mvc.perform(post("/ai/assistant/week").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"days\":[{\"date\":\"" + day + "\",\"maxTemp\":30,\"minTemp\":12}]}")
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isOk());

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(gemini, org.mockito.Mockito.atLeast(3)).ask(prompt.capture(), any());
        var all = prompt.getAllValues();
        org.junit.jupiter.api.Assertions.assertTrue(all.stream().anyMatch(p -> p.contains("Forecast for that day: high of 31 °C, low of 19 °C")));
        org.junit.jupiter.api.Assertions.assertEquals(1, all.stream().filter(p -> p.contains("Forecast for that day")).count());
        org.junit.jupiter.api.Assertions.assertTrue(all.stream().anyMatch(p -> p.contains(day + ": high of 30 °C, low of 12 °C")));
    }
}
