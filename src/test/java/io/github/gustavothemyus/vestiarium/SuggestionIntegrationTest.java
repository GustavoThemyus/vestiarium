package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** Phase 3: POST /suggestions with the seeded account (cold, formal office; hot college). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class SuggestionIntegrationTest {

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

    private long occasion(String token, String name) throws Exception {
        String body = query(token, "/occasions").andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$[?(@.name=='" + name + "')].id");
        return ids.get(0).longValue();
    }

    private long piece(String token, String category, String color, int formality, int band) throws Exception {
        String body = upload(token, "/pieces", "{\"categoryId\":" + idOf(token, "categories", category)
                + ",\"primaryColorId\":" + idOf(token, "colors", color) + ",\"formality\":" + formality
                + ",\"thermalBand\":" + band + ",\"name\":\"" + category + " " + color.toLowerCase() + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String suggest(String token, String json) throws Exception {
        return upload(token, "/suggestions", json).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** Test wardrobe: has a T-shirt, sandals, a black+red pair and a piece too heavy for college. */
    private record Wardrobe(long whiteBlouse, long blackBlouse, long heavyBlouse, long tshirt, long navyPants,
                           long redPants, long sneakers, long sandal, long cardiga, long bag) {
    }

    private Wardrobe wardrobe(String token) throws Exception {
        return new Wardrobe(piece(token, "Blusa", "Branco", 3, 1), piece(token, "Blusa", "Preto", 3, 1),
                piece(token, "Suéter", "Azul", 3, 5), piece(token, "Camiseta", "Cinza", 2, 1),
                piece(token, "Calça", "Azul-marinho", 3, 2), piece(token, "Calça", "Vermelho", 3, 2),
                piece(token, "Tênis", "Branco", 3, 2), piece(token, "Sandália", "Bege", 3, 1),
                piece(token, "Cardigã", "Vinho", 3, 3), piece(token, "Bolsa", "Marrom", 3, 2));
    }

    private List<List<Number>> lookIdsOf(String body) {
        int n = ((List<?>) JsonPath.read(body, "$.looks")).size();
        return java.util.stream.IntStream.range(0, n)
                .mapToObj(i -> (List<Number>) JsonPath.<List<Number>>read(body, "$.looks[" + i + "].items[*].id"))
                .toList();
    }

    private boolean contains(List<Number> ids, long id) {
        return ids.stream().anyMatch(n -> n.longValue() == id);
    }

    // ---------- tests ----------

    @Test
    void officePlusCollegeOnlyGetsLooksSatisfyingBoth() throws Exception {
        String token = register();
        Wardrobe a = wardrobe(token);
        long office = occasion(token, "Escritório");
        long college = occasion(token, "Faculdade");

        String body = suggest(token, "{\"occasionIds\":[" + office + "," + college + "]}");
        List<List<Number>> looks = lookIdsOf(body);

        assertFalse(looks.isEmpty(), body);
        assertTrue(looks.size() <= 5);
        for (List<Number> ids : looks) {
            assertFalse(contains(ids, a.tshirt()), "camiseta é proibida no escritório (RN-10)");
            assertFalse(contains(ids, a.sandal()), "escritório exige calçado fechado (RN-10)");
            assertFalse(contains(ids, a.heavyBlouse()), "base pesada não aguenta a faculdade (RN-14)");
            assertFalse(contains(ids, a.blackBlouse()) && contains(ids, a.redPants()), "preto com vermelho (RN-20)");
            assertTrue(contains(ids, a.cardiga()), "a terceira peça faz a ponte térmica (RN-24)");
        }
        assertTrue(((List<?>) JsonPath.read(body, "$.looks[?(@.withLayer==false)]")).isEmpty());
        // both bands are computed and shown (RN-13)
        assertTrue(((Number) JsonPath.read(body, "$.looks[0].bandWithoutLayer")).intValue() <= 3);
        assertTrue(((Number) JsonPath.read(body, "$.looks[0].bandWithLayer")).intValue() >= 4);
    }

    @Test
    void seededColorTasteIsScoredWithReason() throws Exception {
        String token = register();
        wardrobe(token);
        long college = occasion(token, "Faculdade");

        // seed: white with blue is COMBINA (+3). The navy trousers do not count; white blouse with white sneakers, no pair.
        piece(token, "Calça", "Azul", 3, 2);
        String body = suggest(token, "{\"occasionIds\":[" + college + "]}");

        List<String> reasons = JsonPath.read(body, "$.looks[*].reasons[*]");
        assertTrue(reasons.stream().anyMatch(m -> m.contains("Branco com Azul") && m.contains("+3")), reasons.toString());
    }

    @Test
    void clashVerdictBlocksPairInSuggestions() throws Exception {
        String token = register();
        Wardrobe a = wardrobe(token);
        long college = occasion(token, "Faculdade");
        upload(token, "/verdicts", "{\"pieceAId\":" + a.whiteBlouse() + ",\"pieceBId\":" + a.navyPants()
                + ",\"verdict\":\"NAO_COMBINA\"}").andExpect(status().isOk());

        for (List<Number> ids : lookIdsOf(suggest(token, "{\"occasionIds\":[" + college + "]}"))) {
            assertFalse(contains(ids, a.whiteBlouse()) && contains(ids, a.navyPants()), "RN-16");
        }
    }

    @Test
    void unavailablePieceIsNeverSuggestedAndPinningOneGives422() throws Exception {
        String token = register();
        Wardrobe a = wardrobe(token);
        long college = occasion(token, "Faculdade");
        mvc.perform(patch("/pieces/" + a.sneakers() + "/availability").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false}")).andExpect(status().isOk());

        for (List<Number> ids : lookIdsOf(suggest(token, "{\"occasionIds\":[" + college + "]}"))) {
            assertFalse(contains(ids, a.sneakers()), "RN-05");
        }
        upload(token, "/suggestions", "{\"occasionIds\":[" + college + "],\"pinnedPieceIds\":[" + a.sneakers() + "]}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("PIECE_UNAVAILABLE"));
    }

    @Test
    void constraintsPinExcludeAndRequireLayer() throws Exception {
        String token = register();
        Wardrobe a = wardrobe(token);
        long home = occasion(token, "Casa");

        List<List<Number>> pinnedOne = lookIdsOf(suggest(token,
                "{\"occasionIds\":[" + home + "],\"pinnedPieceIds\":[" + a.whiteBlouse() + "]}"));
        assertFalse(pinnedOne.isEmpty());
        pinnedOne.forEach(ids -> assertTrue(contains(ids, a.whiteBlouse())));

        List<List<Number>> withoutCardigan = lookIdsOf(suggest(token,
                "{\"occasionIds\":[" + home + "],\"excludedCategoryIds\":[" + idOf(token, "categories", "Cardigã") + "]}"));
        withoutCardigan.forEach(ids -> assertFalse(contains(ids, a.cardiga())));

        String required = suggest(token, "{\"occasionIds\":[" + home + "],\"requireLayer\":true}");
        assertTrue(((List<?>) JsonPath.read(required, "$.looks[?(@.withLayer==false)]")).isEmpty());
    }

    @Test
    void forecastDropsHeavyPieceWhenHotAndAsksForLayerWhenCold() throws Exception {
        String token = register();
        Wardrobe a = wardrobe(token);
        long home = occasion(token, "Casa");

        // 31 °C: without the sweater the band is 5 (RF-25)
        String hot = suggest(token, "{\"occasionIds\":[" + home + "],\"maxTemperatureC\":31,\"minTemperatureC\":22}");
        assertFalse(lookIdsOf(hot).isEmpty());
        lookIdsOf(hot).forEach(ids -> assertFalse(contains(ids, a.heavyBlouse()), "suéter em dia de 31 °C"));
        assertTrue(((String) JsonPath.read(hot, "$.weather")).contains("31"));

        // low of 10 °C: every look comes with a third piece
        String cold = suggest(token, "{\"occasionIds\":[" + home + "],\"maxTemperatureC\":20,\"minTemperatureC\":10}");
        assertFalse(lookIdsOf(cold).isEmpty());
        // cold requires an effective band >= 4: either the bottom is already warm (sweater) or the third piece completes it
        assertTrue(((List<?>) JsonPath.read(cold, "$.looks[?(@.withLayer==false && @.bandWithoutLayer<4)]"))
                .isEmpty(), "look sem terceira peça só passa se a base já aguenta o frio");
        assertTrue(((List<?>) JsonPath.read(cold, "$.looks[?(@.withLayer==true && @.bandWithLayer<4)]"))
                .isEmpty());
        // a mild day and no forecast change nothing
        assertTrue(((String) JsonPath.read(suggest(token,
                "{\"occasionIds\":[" + home + "],\"maxTemperatureC\":24,\"minTemperatureC\":18}"), "$.weather"))
                .contains("ameno"));
        assertNull(JsonPath.<String>read(suggest(token, "{\"occasionIds\":[" + home + "]}"), "$.weather"));
    }

    @Test
    void openFootwearComesFromCategoryFieldNotName() throws Exception {
        String token = register();
        Wardrobe a = wardrobe(token);
        long office = occasion(token, "Escritório");

        // a category with a name the app would never recognize, marked as open by the user
        upload(token, "/catalogs/categories", "{\"name\":\"Salto vazado\",\"defaultSlot\":\"CALCADO\",\"openFootwear\":true}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.openFootwear").value(true));
        long openOne = piece(token, "Salto vazado", "Preto", 3, 1);
        String pinnedOpen = suggest(token, "{\"occasionIds\":[" + office + "],\"pinnedPieceIds\":[" + openOne + "]}");
        assertTrue(lookIdsOf(pinnedOpen).isEmpty(), "calçado marcado como aberto não serve para o escritório");

        // the seeded sandals come marked as open; unmarking releases them
        long sandalCategory = idOf(token, "categories", "Sandália");
        String pinnedSandal = "{\"occasionIds\":[" + office + "],\"pinnedPieceIds\":[" + a.sandal() + "]}";
        assertTrue(lookIdsOf(suggest(token, pinnedSandal)).isEmpty());
        mvc.perform(put("/catalogs/categories/" + sandalCategory).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sandália\",\"defaultSlot\":\"CALCADO\",\"openFootwear\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.openFootwear").value(false));
        assertFalse(lookIdsOf(suggest(token, pinnedSandal)).isEmpty(), "sandália marcada como fechada passa");
    }

    @Test
    void openFootwearOnlyAppliesToFootwearCategory() throws Exception {
        String token = register();
        upload(token, "/catalogs/categories", "{\"name\":\"Colete\",\"defaultSlot\":\"TERCEIRA_PECA\",\"openFootwear\":true}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.openFootwear").value(false));
        String categories = query(token, "/catalogs/categories").andReturn().getResponse().getContentAsString();
        assertEquals(true, JsonPath.<List<Boolean>>read(categories, "$[?(@.name=='Sandália')].openFootwear").get(0));
        assertEquals(false, JsonPath.<List<Boolean>>read(categories, "$[?(@.name=='Tênis')].openFootwear").get(0));
    }

    @Test
    void accessoriesAreIncludedByDefaultAndSkippedWhenTurnedOff() throws Exception {
        String token = register();
        wardrobe(token);
        long home = occasion(token, "Casa");
        piece(token, "Colar", "Marrom", 3, 1);
        piece(token, "Óculos", "Preto", 3, 1);
        piece(token, "Cinto", "Marrom", 3, 1);

        String com = suggest(token, "{\"occasionIds\":[" + home + "]}");
        assertFalse(((List<?>) JsonPath.read(com, "$.looks[?(@.items[?(@.slot=='ACESSORIO')])]")).isEmpty(),
                "por padrão os acessórios completam o look");
        int lookCount = ((List<?>) JsonPath.read(com, "$.looks")).size();
        for (int i = 0; i < lookCount; i++) {
            int accessories = ((List<?>) JsonPath.read(com, "$.looks[" + i + "].items[?(@.slot=='ACESSORIO')]")).size();
            assertTrue(accessories <= 2, "no máximo 2 acessórios sugeridos");
        }

        String without = suggest(token, "{\"occasionIds\":[" + home + "],\"includeAccessories\":false}");
        assertTrue(((List<?>) JsonPath.read(without, "$.looks[*].items[?(@.slot=='ACESSORIO')]")).isEmpty());
    }

    @Test
    void noPiecesGivesEmptyListWithNotice() throws Exception {
        String token = register();
        long home = occasion(token, "Casa");

        String body = suggest(token, "{\"occasionIds\":[" + home + "]}");

        assertEquals(0, ((List<?>) JsonPath.read(body, "$.looks")).size());
        assertFalse(((List<?>) JsonPath.read(body, "$.notices")).isEmpty());
    }

    @Test
    void validationAndIsolationBetweenUsers() throws Exception {
        String owner = register();
        String other = register();
        Wardrobe a = wardrobe(owner);
        long ownersOccasion = occasion(owner, "Casa");
        long othersOccasion = occasion(other, "Casa");

        upload(owner, "/suggestions", "{\"occasionIds\":[]}").andExpect(status().isBadRequest());
        mvc.perform(post("/suggestions").contentType(MediaType.APPLICATION_JSON).content("{\"occasionIds\":[1]}"))
                .andExpect(status().isUnauthorized());
        // another account's occasion and piece do not exist for whoever asks (RNF-06)
        upload(other, "/suggestions", "{\"occasionIds\":[" + ownersOccasion + "]}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("OCCASION_NOT_FOUND"));
        upload(other, "/suggestions", "{\"occasionIds\":[" + othersOccasion + "],\"pinnedPieceIds\":[" + a.whiteBlouse() + "]}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PIECE_NOT_FOUND"));
    }
}
