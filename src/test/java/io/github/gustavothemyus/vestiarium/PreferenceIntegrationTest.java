package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Phase 4: color preferences (RF-32, RF-34) and learning by counting (RN-21, RN-22, RN-23). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PreferenceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    // ---------- helpers ----------

    private String register() throws Exception {
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fernanda\",\"email\":\"" + UUID.randomUUID()
                                + "@teste.com\",\"password\":\"senha1234\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private ResultActions query(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private ResultActions upload(String token, String url, String json) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long idOf(String token, String route, String name) throws Exception {
        String body = query(token, "/catalogs/" + route).andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$[?(@.name=='" + name + "')].id");
        return ids.get(0).longValue();
    }

    private long piece(String token, String category, String color) throws Exception {
        String body = upload(token, "/pieces", "{\"categoryId\":" + idOf(token, "categories", category)
                + ",\"primaryColorId\":" + idOf(token, "colors", color) + ",\"formality\":3,\"thermalBand\":2,"
                + "\"name\":\"" + category + " " + color + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** Look with three pieces; returns the id of the look and of the pieces. */
    private long[] look(String token, String topColor, String bottomColor, String footwearColor) throws Exception {
        long t = piece(token, "Blusa", topColor);
        long b = piece(token, "Calça", bottomColor);
        long c = piece(token, "Tênis", footwearColor);
        String body = upload(token, "/looks", "{\"pieceIds\":[" + t + "," + b + "," + c + "],\"occasionIds\":[]}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new long[]{((Number) JsonPath.read(body, "$.id")).longValue(), t, b, c};
    }

    private void use(String token, long look) throws Exception {
        upload(token, "/looks/" + look + "/use", "").andExpect(status().isOk());
    }

    private void release(String token, long look) throws Exception {
        upload(token, "/looks/" + look + "/release", "").andExpect(status().isOk());
    }

    private String preferences(String token) throws Exception {
        return query(token, "/preferences/colors").andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private int howMany(String body, String filter) {
        return ((List<?>) JsonPath.read(body, filter)).size();
    }

    // ---------- tests ----------

    @Test
    void newAccountShowsThreeManualPairs() throws Exception {
        String body = preferences(register());

        assertEquals(3, howMany(body, "$.preferences[?(@.origin=='MANUAL')]"));
        assertEquals(0, howMany(body, "$.preferences[?(@.origin=='APRENDIDA')]"));
        assertEquals(1, howMany(body, "$.preferences[?(@.verdict=='NAO_COMBINA')]"));
        assertEquals(0, howMany(body, "$.underObservation"));
    }

    @Test
    void afterThreeUsesLookPairsBecomeVisibleDeletableLearnedPreference() throws Exception {
        String token = register();
        long[] l = look(token, "Rosa", "Verde", "Branco"); // none of these pairs is in the seed

        use(token, l[0]);
        String one = preferences(token);
        assertEquals(0, howMany(one, "$.preferences[?(@.origin=='APRENDIDA')]"));
        assertEquals(3, howMany(one, "$.underObservation[?(@.weight==1)]"), "RN-23: o que está em observação aparece");

        release(token, l[0]);
        use(token, l[0]);
        release(token, l[0]);
        use(token, l[0]);
        String three = preferences(token);
        assertEquals(3, howMany(three, "$.preferences[?(@.origin=='APRENDIDA' && @.verdict=='COMBINA' && @.weight==3)]"));
        assertEquals(0, howMany(three, "$.underObservation"), "virou preferência: sai da observação");

        // deleting a learned one resets the count: it does not come back by itself on the next use
        List<Number> learnedOnes = JsonPath.read(three, "$.preferences[?(@.origin=='APRENDIDA')].id");
        long deleted = learnedOnes.get(0).longValue();
        mvc.perform(delete("/preferences/colors/" + deleted).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        release(token, l[0]);
        use(token, l[0]);
        String after = preferences(token);
        assertEquals(2, howMany(after, "$.preferences[?(@.origin=='APRENDIDA')]"));
        assertEquals(1, howMany(after, "$.underObservation[?(@.weight==1)]"), "recomeça do 1, não volta com peso 4");
    }

    @Test
    void manualPreferenceIsNeverChangedByLearning() throws Exception {
        String token = register();
        long[] l = look(token, "Branco", "Azul", "Preto"); // white with blue is already a manual COMBINA in the seed

        use(token, l[0]);
        release(token, l[0]);
        use(token, l[0]);
        release(token, l[0]);
        use(token, l[0]);
        String body = preferences(token);

        assertEquals(3, howMany(body, "$.preferences[?(@.origin=='MANUAL')]"));
        assertEquals(0, howMany(body, "$.preferences[?(@.origin=='MANUAL' && @.weight!=0)]"));
        assertEquals(2, howMany(body, "$.preferences[?(@.origin=='APRENDIDA')]"),
                "só os outros dois pares (branco-preto e azul-preto) aprenderam");
    }

    @Test
    void marksChangesAndDeletesColorPreference() throws Exception {
        String token = register();
        long pink = idOf(token, "colors", "Rosa");
        long green = idOf(token, "colors", "Verde");

        String created = upload(token, "/preferences/colors",
                "{\"colorAId\":" + pink + ",\"colorBId\":" + green + ",\"verdict\":\"NAO_COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.origin").value("MANUAL")).andReturn()
                .getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        // the same pair in reverse order replaces the verdict instead of duplicating
        upload(token, "/preferences/colors",
                "{\"colorAId\":" + green + ",\"colorBId\":" + pink + ",\"verdict\":\"COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.verdict").value("COMBINA"));
        assertEquals(4, howMany(preferences(token), "$.preferences"));

        upload(token, "/preferences/colors",
                "{\"colorAId\":" + pink + ",\"colorBId\":" + pink + ",\"verdict\":\"COMBINA\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PREFERENCE_SAME_COLOR"));

        mvc.perform(delete("/preferences/colors/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        assertEquals(3, howMany(preferences(token), "$.preferences"));
    }

    @Test
    void anotherAccountsPreferenceIsInvisible() throws Exception {
        String owner = register();
        String other = register();
        long ownerIdOf = ((Number) JsonPath.read(preferences(owner), "$.preferences[0].id")).longValue();

        mvc.perform(delete("/preferences/colors/" + ownerIdOf).header("Authorization", "Bearer " + other))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PREFERENCIA_NAO_ENCONTRADA"));
        upload(other, "/preferences/colors", "{\"colorAId\":" + idOf(owner, "colors", "Rosa") + ",\"colorBId\":"
                + idOf(owner, "colors", "Verde") + ",\"verdict\":\"COMBINA\"}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COLOR_NOT_FOUND"));
        mvc.perform(get("/preferences/colors")).andExpect(status().isUnauthorized());
    }

    @Test
    void refusingSuggestedLookLowersScoreWithoutEliminating() throws Exception {
        String token = register();
        long[] l = look(token, "Rosa", "Verde", "Branco");
        long home = ((Number) JsonPath.<List<Number>>read(query(token, "/occasions").andReturn().getResponse()
                .getContentAsString(), "$[?(@.name=='Casa')].id").get(0)).longValue();
        String refusal = "{\"pieceIds\":[" + l[1] + "," + l[2] + "," + l[3] + "]}";

        upload(token, "/suggestions/refuse", refusal).andExpect(status().isNoContent());
        upload(token, "/suggestions/refuse", refusal).andExpect(status().isNoContent());

        String body = preferences(token);
        assertEquals(3, howMany(body, "$.underObservation[?(@.weight==-2)]"));
        assertEquals(0, howMany(body, "$.preferences[?(@.origin=='APRENDIDA')]"), "recusa nunca cria preferência");

        String suggestion = upload(token, "/suggestions", "{\"occasionIds\":[" + home + "]}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(1, howMany(suggestion, "$.looks"), "continua sendo sugerido: só perde pontos");
        List<String> reasons = JsonPath.read(suggestion, "$.looks[0].reasons[*]");
        assertTrue(reasons.stream().anyMatch(m -> m.contains("recusou essa combinação 2 vezes") && m.contains("(-1)")),
                reasons.toString());
    }

    @Test
    void refusalValidatesInputAndIgnoresOthersPieces() throws Exception {
        String owner = register();
        String other = register();
        long[] l = look(owner, "Rosa", "Verde", "Branco");

        upload(owner, "/suggestions/refuse", "{\"pieceIds\":[]}").andExpect(status().isBadRequest());
        upload(other, "/suggestions/refuse", "{\"pieceIds\":[" + l[1] + "," + l[2] + "," + l[3] + "]}")
                .andExpect(status().isNoContent());

        assertEquals(0, howMany(preferences(owner), "$.underObservation"), "peça de outra conta não conta (RNF-06)");
        assertEquals(0, howMany(preferences(other), "$.underObservation"));
    }
}
