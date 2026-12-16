package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.gustavothemyus.vestiarium.shared.Dates;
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

/** Phase 2: looks, use, schedule, verdicts, stats and deleting a piece that is in a look (RN-01..08, RN-26). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class LookScheduleIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    // ---------- helpers ----------

    private String register() throws Exception {
        String email = UUID.randomUUID() + "@teste.com";
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fernanda\",\"email\":\"" + email + "\",\"password\":\"senha1234\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private ResultActions query(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private ResultActions upload(String method, String token, String url, String json) throws Exception {
        var req = switch (method) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            default -> patch(url);
        };
        return mvc.perform(req.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions deleteAs(String token, String url) throws Exception {
        return mvc.perform(delete(url).header("Authorization", "Bearer " + token));
    }

    private long id(String body) {
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long idOf(String token, String route, String name) throws Exception {
        String body = query(token, "/catalogs/" + route).andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$[?(@.name=='" + name + "')].id");
        return ids.get(0).longValue();
    }

    private long piece(String token, String category) throws Exception {
        String body = upload("POST", token, "/pieces", "{\"categoryId\":" + idOf(token, "categories", category) + "}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return id(body);
    }

    private String json(String name, List<Long> occasions, long... pieces) {
        var ids = new StringBuilder();
        for (long p : pieces) {
            ids.append(ids.length() > 0 ? "," : "").append(p);
        }
        return "{\"name\":" + (name == null ? "null" : "\"" + name + "\"") + ",\"occasionIds\":" + occasions
                + ",\"pieceIds\":[" + ids + "]}";
    }

    private long occasion(String token, String name) throws Exception {
        String body = query(token, "/occasions").andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$[?(@.name=='" + name + "')].id");
        return ids.get(0).longValue();
    }

    /** Full look: blouse, trousers, sneakers, bag and belt. Returns the ids in the same order. */
    private long[] lookPieces(String token) throws Exception {
        return new long[]{piece(token, "Blusa"), piece(token, "Calça"), piece(token, "Tênis"), piece(token, "Bolsa"),
                piece(token, "Cinto")};
    }

    // ---------- look ----------

    @Test
    void buildsLookWithBagAndAccessoryInCollageOrder() throws Exception {
        String token = register();
        long[] p = lookPieces(token);
        long office = occasion(token, "Escritório");

        // sent in shuffled order on purpose: the collage comes out top, bottom, footwear, bag, accessory
        String body = upload("POST", token, "/looks",
                json("Segunda", List.of(office), p[4], p[3], p[2], p[1], p[0]))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Segunda"))
                .andExpect(jsonPath("$.incomplete").value(false))
                .andExpect(jsonPath("$.favorite").value(false))
                .andExpect(jsonPath("$.occasionIds[0]").value((int) office))
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].slot").value("TOPO"))
                .andExpect(jsonPath("$.items[1].slot").value("BASE"))
                .andExpect(jsonPath("$.items[2].slot").value("CALCADO"))
                .andExpect(jsonPath("$.items[3].slot").value("BOLSA"))
                .andExpect(jsonPath("$.items[4].slot").value("ACESSORIO"))
                .andReturn().getResponse().getContentAsString();

        query(token, "/looks/" + id(body)).andExpect(status().isOk());
        query(token, "/looks").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void invalidLookIsBlockedWithRuleCode() throws Exception {
        String token = register();
        long blouse = piece(token, "Blusa");
        long pants = piece(token, "Calça");
        long sneakers = piece(token, "Tênis");
        long dress = piece(token, "Vestido");

        upload("POST", token, "/looks", json(null, List.of(), blouse, pants))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("LOOK_INCOMPLETE"));
        upload("POST", token, "/looks", json(null, List.of(), dress, blouse, sneakers))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LOOK_ONE_PIECE_BLOCKS"));
        upload("POST", token, "/looks", json(null, List.of(), blouse, blouse, pants, sneakers))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("LOOK_REPEATED_PIECE"));
        upload("POST", token, "/looks", json(null, List.of(), dress, sneakers)).andExpect(status().isCreated());
        upload("POST", token, "/looks", json(null, List.of(9999999L), dress, sneakers))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("OCCASION_INVALID"));
    }

    @Test
    void usingLookMarksAllPiecesAndReleaseUndoes() throws Exception {
        String token = register();
        long[] p = lookPieces(token);
        long look = id(upload("POST", token, "/looks", json(null, List.of(), p[0], p[1], p[2], p[3], p[4]))
                .andReturn().getResponse().getContentAsString());

        upload("POST", token, "/looks/" + look + "/use", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.available==true)]").isEmpty());
        for (long pieceId : p) {
            query(token, "/pieces/" + pieceId).andExpect(jsonPath("$.available").value(false))
                    .andExpect(jsonPath("$.timesUsed").value(1))
                    .andExpect(jsonPath("$.lastUse").value(Dates.today().toString()));
        }

        // using it again does not count twice: only the change from available to used counts (RN-06)
        upload("POST", token, "/looks/" + look + "/use", "").andExpect(status().isOk());
        query(token, "/pieces/" + p[0]).andExpect(jsonPath("$.timesUsed").value(1));

        upload("POST", token, "/looks/" + look + "/release", "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[?(@.available==false)]").isEmpty());
        query(token, "/pieces/" + p[0]).andExpect(jsonPath("$.timesUsed").value(1));
    }

    @Test
    void editFavoriteAndDeleteLook() throws Exception {
        String token = register();
        long[] p = lookPieces(token);
        long look = id(upload("POST", token, "/looks", json("A", List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        upload("PUT", token, "/looks/" + look, json("B", List.of(), p[0], p[1], p[2], p[3]))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("B"))
                .andExpect(jsonPath("$.items.length()").value(4));
        upload("PATCH", token, "/looks/" + look + "/favorite", "{\"favorite\":true}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.favorite").value(true));
        query(token, "/looks?favorites=true").andExpect(jsonPath("$.length()").value(1));
        deleteAs(token, "/looks/" + look).andExpect(status().isNoContent());
        query(token, "/looks/" + look).andExpect(status().isNotFound());
        query(token, "/pieces/" + p[0]).andExpect(status().isOk());
    }

    // ---------- deleting a piece (RF-08, RN-26) ----------

    @Test
    void deletingPieceInLookAsksConfirmationAndLeavesItIncomplete() throws Exception {
        String token = register();
        long[] p = lookPieces(token);
        long look = id(upload("POST", token, "/looks", json("Faculdade", List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        deleteAs(token, "/pieces/" + p[0]).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PIECE_IN_LOOKS"));
        query(token, "/pieces/" + p[0]).andExpect(status().isOk());

        deleteAs(token, "/pieces/" + p[0] + "?confirm=true").andExpect(status().isNoContent());
        query(token, "/looks/" + look).andExpect(status().isOk())
                .andExpect(jsonPath("$.incomplete").value(true))
                .andExpect(jsonPath("$.items.length()").value(2));
        upload("POST", token, "/looks/" + look + "/use", "")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LOOK_INCOMPLETE"));

        // fixing the look with a new blouse removes the warning
        long newOne = piece(token, "Camisa");
        upload("PUT", token, "/looks/" + look, json("Faculdade", List.of(), newOne, p[1], p[2]))
                .andExpect(status().isOk()).andExpect(jsonPath("$.incomplete").value(false));
    }

    @Test
    void deletingUnusedPieceNeedsNoConfirmation() throws Exception {
        String token = register();
        long loose = piece(token, "Blusa");
        deleteAs(token, "/pieces/" + loose).andExpect(status().isNoContent());
    }

    // ---------- schedule ----------

    @Test
    void scheduleShowsThirtyDaysAndDoesNotReserveToday() throws Exception {
        String token = register();
        long[] p = lookPieces(token);
        long office = occasion(token, "Escritório");
        long look = id(upload("POST", token, "/looks", json("Reunião", List.of(office), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());
        var tomorrow = Dates.today().plusDays(1);

        upload("PUT", token, "/schedule/" + tomorrow, "{\"lookId\":" + look + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(tomorrow.toString()))
                .andExpect(jsonPath("$.occasionIds[0]").value((int) office)); // inherited from the look

        query(token, "/schedule")
                .andExpect(jsonPath("$.length()").value(30))
                .andExpect(jsonPath("$[29].date").value(Dates.today().plusDays(29).toString()))
                .andExpect(jsonPath("$[0].date").value(Dates.today().toString()))
                .andExpect(jsonPath("$[0].look").doesNotExist())
                .andExpect(jsonPath("$[1].look.id").value((int) look))
                .andExpect(jsonPath("$[1].look.items.length()").value(3));

        // RN-08: scheduling does not make anything unavailable today
        query(token, "/pieces/" + p[0]).andExpect(jsonPath("$.available").value(true));

        // rescheduling the same day swaps the look, it does not duplicate
        long another = id(upload("POST", token, "/looks", json("Outro", List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());
        upload("PUT", token, "/schedule/" + tomorrow, "{\"lookId\":" + another + ",\"occasionIds\":[]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.occasionIds.length()").value(0));
        query(token, "/schedule").andExpect(jsonPath("$[1].look.id").value((int) another));

        deleteAs(token, "/schedule/" + tomorrow).andExpect(status().isNoContent());
        query(token, "/schedule").andExpect(jsonPath("$[1].look").doesNotExist());

        // the last day of the window (today + 29) is accepted; the next one is not
        upload("PUT", token, "/schedule/" + Dates.today().plusDays(29), "{\"lookId\":" + look + "}").andExpect(status().isOk());
        query(token, "/schedule").andExpect(jsonPath("$[29].look.id").value((int) look));
        upload("PUT", token, "/schedule/" + Dates.today().plusDays(30), "{\"lookId\":" + look + "}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("DATE_TOO_FAR"));
    }

    @Test
    void scheduleRejectsPastDateAndIncompleteLook() throws Exception {
        String token = register();
        long[] p = lookPieces(token);
        long look = id(upload("POST", token, "/looks", json(null, List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        upload("PUT", token, "/schedule/" + Dates.today().minusDays(1), "{\"lookId\":" + look + "}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("DATE_IN_PAST"));

        deleteAs(token, "/pieces/" + p[1] + "?confirm=true").andExpect(status().isNoContent());
        upload("PUT", token, "/schedule/" + Dates.today(), "{\"lookId\":" + look + "}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LOOK_INCOMPLETE"));
    }

    // ---------- verdict (RF-21) ----------

    @Test
    void pairVerdictIgnoresOrderAndIsReplaced() throws Exception {
        String token = register();
        long a = piece(token, "Blusa");
        long b = piece(token, "Calça");

        upload("POST", token, "/verdicts", "{\"pieceAId\":" + b + ",\"pieceBId\":" + a + ",\"verdict\":\"NAO_COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.verdict").value("NAO_COMBINA"))
                .andExpect(jsonPath("$.pieceA.id").value((int) a)); // stored with the lower id first
        upload("POST", token, "/verdicts", "{\"pieceAId\":" + a + ",\"pieceBId\":" + b + ",\"verdict\":\"COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.verdict").value("COMBINA"));

        String list = query(token, "/verdicts?pieceId=" + a).andExpect(jsonPath("$.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        query(token, "/verdicts?pieceId=999999").andExpect(jsonPath("$.length()").value(0));

        upload("POST", token, "/verdicts", "{\"pieceAId\":" + a + ",\"pieceBId\":" + a + ",\"verdict\":\"COMBINA\"}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("VERDICT_SAME_PIECE"));
        upload("POST", token, "/verdicts", "{\"pieceAId\":" + a + ",\"pieceBId\":999999,\"verdict\":\"COMBINA\"}")
                .andExpect(status().isNotFound());

        deleteAs(token, "/verdicts/" + ((Number) JsonPath.read(list, "$[0].id")).longValue())
                .andExpect(status().isNoContent());
        query(token, "/verdicts").andExpect(jsonPath("$.length()").value(0));
    }

    // ---------- stats (RF-28) ----------

    @Test
    void statsShowUsesLastUseAndNeverUsed() throws Exception {
        String token = register();
        long used = piece(token, "Blusa");
        long idle = piece(token, "Calça");

        upload("PATCH", token, "/pieces/" + used + "/availability", "{\"available\":false}").andExpect(status().isOk());
        upload("PATCH", token, "/pieces/" + used + "/availability", "{\"available\":true}").andExpect(status().isOk());
        upload("PATCH", token, "/pieces/" + used + "/availability", "{\"available\":false}").andExpect(status().isOk());

        query(token, "/stats")
                .andExpect(jsonPath("$.totalPieces").value(2))
                .andExpect(jsonPath("$.neverUsedOnes").value(1))
                .andExpect(jsonPath("$.totalUses").value(2))
                .andExpect(jsonPath("$.items[0].id").value((int) used))
                .andExpect(jsonPath("$.items[0].timesUsed").value(2))
                .andExpect(jsonPath("$.items[0].lastUse").value(Dates.today().toString()))
                .andExpect(jsonPath("$.items[1].id").value((int) idle))
                .andExpect(jsonPath("$.items[1].neverUsed").value(true));
        query(token, "/stats?neverUsedOnes=true")
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalPieces").value(2));
    }

    // ---------- isolation (RNF-06) ----------

    @Test
    void anotherAccountCannotSeeOrUseOthersData() throws Exception {
        String owner = register();
        String other = register();
        long[] p = lookPieces(owner);
        long look = id(upload("POST", owner, "/looks", json(null, List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        query(other, "/looks").andExpect(jsonPath("$.length()").value(0));
        query(other, "/looks/" + look).andExpect(status().isNotFound());
        upload("POST", other, "/looks/" + look + "/use", "").andExpect(status().isNotFound());
        upload("PATCH", other, "/looks/" + look + "/favorite", "{\"favorite\":true}").andExpect(status().isNotFound());
        deleteAs(other, "/looks/" + look).andExpect(status().isNotFound());
        upload("PUT", other, "/schedule/" + Dates.today(), "{\"lookId\":" + look + "}").andExpect(status().isNotFound());
        upload("POST", other, "/looks", json(null, List.of(), p[0], p[1], p[2])).andExpect(status().isNotFound());
        upload("POST", other, "/verdicts",
                "{\"pieceAId\":" + p[0] + ",\"pieceBId\":" + p[1] + ",\"verdict\":\"COMBINA\"}").andExpect(status().isNotFound());
        query(other, "/stats").andExpect(jsonPath("$.totalPieces").value(0));
        // none of this touched the owner's piece
        query(owner, "/pieces/" + p[0]).andExpect(jsonPath("$.available").value(true));
        assertEquals(3, ((List<?>) JsonPath.read(
                query(owner, "/looks/" + look).andReturn().getResponse().getContentAsString(), "$.items")).size());
    }
}
