package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CatalogPieceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    // ---------- helpers ----------

    private String register() throws Exception {
        String email = UUID.randomUUID() + "@teste.com";
        String body = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fernanda\",\"email\":\"" + email + "\",\"password\":\"senha1234\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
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

    private long idOf(String token, String route, String name) throws Exception {
        String body = query(token, "/catalogs/" + route + "?includeInactiveOnes=true").andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$[?(@.name=='" + name + "')].id");
        return ids.get(0).longValue();
    }

    private long createPiece(String token, String json) throws Exception {
        String body = upload("POST", token, "/pieces", json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    // ---------- tests ----------

    @Test
    void newAccountHasColorsPatternsAndNotApplicableSleeve() throws Exception {
        String token = register();

        query(token, "/catalogs/colors")
                .andExpect(jsonPath("$[?(@.name=='Cinza claro')].neutral").value(true))
                .andExpect(jsonPath("$[?(@.name=='Grafite')].neutral").value(true))
                .andExpect(jsonPath("$[?(@.name=='Rosé')].neutral").value(false))
                .andExpect(jsonPath("$[?(@.name=='Rosé')].hex").value("#E3AEA9"));
        query(token, "/catalogs/patterns")
                .andExpect(jsonPath("$[?(@.name=='Lisa')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name=='Mesclada')]").isNotEmpty());
        query(token, "/catalogs/fabrics")
                .andExpect(jsonPath("$[?(@.name=='Couro legítimo')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name=='Couro sintético')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name=='Poliéster')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name=='Tule')]").isNotEmpty());
        // "Não se enquadra" goes after "Longa" (the sleeve list follows its own order)
        query(token, "/catalogs/sleeve-lengths")
                .andExpect(jsonPath("$[0].name").value("Sem manga"))
                .andExpect(jsonPath("$[4].name").value("Não se enquadra"))
                .andExpect(jsonPath("$[4].order").value(5));
    }

    @Test
    void aloneNotApplicableIsStoredAndNeverAsksForLayer() throws Exception {
        String token = register();
        long pants = idOf(token, "categories", "Calça");

        // even if the app sends wornAlone=false along, "not applicable" wins
        long id = createPiece(token, "{\"categoryId\":" + pants + ",\"aloneNotApplicable\":true,\"wornAlone\":false}");
        query(token, "/pieces/" + id)
                .andExpect(jsonPath("$.aloneNotApplicable").value(true))
                .andExpect(jsonPath("$.wornAlone").value(true));

        long blouse = idOf(token, "categories", "Blusa");
        long other = createPiece(token, "{\"categoryId\":" + blouse + "}");
        query(token, "/pieces/" + other)
                .andExpect(jsonPath("$.aloneNotApplicable").value(false))
                .andExpect(jsonPath("$.wornAlone").value(true));

        upload("PUT", token, "/pieces/" + id, "{\"categoryId\":" + pants + ",\"aloneNotApplicable\":false}")
                .andExpect(jsonPath("$.aloneNotApplicable").value(false));
    }

    @Test
    void registrationSeedsCatalogsAndPreferences() throws Exception {
        String token = register();

        query(token, "/catalogs/colors").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(19));
        query(token, "/catalogs/categories")
                .andExpect(jsonPath("$[?(@.name=='Bolsa')].defaultSlot").value("BOLSA"))
                .andExpect(jsonPath("$[?(@.name=='Cinto')].defaultSlot").value("ACESSORIO"))
                .andExpect(jsonPath("$[?(@.name=='Blazer')].defaultSlot").value("TERCEIRA_PECA"));

        long tshirt = idOf(token, "categories", "Camiseta");
        query(token, "/occasions")
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[?(@.name=='Escritório')].minimumFormality").value(3))
                .andExpect(jsonPath("$[?(@.name=='Escritório')].requiresClosedFootwear").value(true))
                .andExpect(jsonPath("$[?(@.name=='Escritório')].bannedCategoryIds[0]").value((int) tshirt));
    }

    @Test
    void seededTasteIsStoredAsManualPreference() throws Exception {
        String token = register();
        long black = idOf(token, "colors", "Preto");
        long red = idOf(token, "colors", "Vermelho");

        long total = jdbc.sql("SELECT count(*) FROM preferencia_cor p WHERE p.cor_a_id IN (:ids) AND origem = 'MANUAL'")
                .param("ids", List.of(black, red)).query(Long.class).single();
        assertEquals(1, total);
        String verdict = jdbc.sql("SELECT veredito FROM preferencia_cor WHERE cor_a_id = :a AND cor_b_id = :b")
                .param("a", Math.min(black, red)).param("b", Math.max(black, red))
                .query(String.class).single();
        assertEquals("NAO_COMBINA", verdict);
    }

    @Test
    void quickCreateWithOnlyCategoryUsesDefaultSlot() throws Exception {
        String token = register();
        long blouse = idOf(token, "categories", "Blusa");
        long bag = idOf(token, "categories", "Bolsa");

        upload("POST", token, "/pieces", "{\"categoryId\":" + blouse + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slot").value("TOPO"))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.timesUsed").value(0));
        upload("POST", token, "/pieces", "{\"categoryId\":" + bag + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slot").value("BOLSA"));
    }

    @Test
    void layeredFiltersAccumulate() throws Exception {
        String token = register();
        long blouse = idOf(token, "categories", "Blusa");
        long pants = idOf(token, "categories", "Calça");
        long white = idOf(token, "colors", "Branco");
        long blue = idOf(token, "colors", "Azul");

        String tag = upload("POST", token, "/tags", "{\"name\":\"queridinha\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long favoritePiece = ((Number) JsonPath.read(tag, "$.id")).longValue();

        createPiece(token, "{\"name\":\"Blusa de seda\",\"categoryId\":" + blouse + ",\"primaryColorId\":" + white
                + ",\"formality\":4,\"tagIds\":[" + favoritePiece + "]}");
        createPiece(token, "{\"name\":\"Blusa jeans\",\"categoryId\":" + blouse + ",\"primaryColorId\":" + blue
                + ",\"formality\":2}");
        long whitePants = createPiece(token, "{\"categoryId\":" + pants + ",\"primaryColorId\":" + white
                + ",\"formality\":3}");

        query(token, "/pieces").andExpect(jsonPath("$.total").value(3));
        query(token, "/pieces?category=" + blouse).andExpect(jsonPath("$.total").value(2));
        query(token, "/pieces?category=" + blouse + "&primaryColor=" + white).andExpect(jsonPath("$.total").value(1));
        query(token, "/pieces?primaryColor=" + white + "&formalityMin=3&formalityMax=3")
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value((int) whitePants));
        query(token, "/pieces?tags=" + favoritePiece).andExpect(jsonPath("$.total").value(1));
        query(token, "/pieces?search=queridinha").andExpect(jsonPath("$.total").value(1));
        query(token, "/pieces?search=JEANS").andExpect(jsonPath("$.total").value(1));
        query(token, "/pieces?category=" + pants + "&tags=" + favoritePiece).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void userCannotSeeOrUseAnotherAccountsData() throws Exception {
        String ownerToken = register();
        String otherToken = register();
        long blouse = idOf(ownerToken, "categories", "Blusa");
        long ownPiece = createPiece(ownerToken, "{\"categoryId\":" + blouse + "}");

        query(otherToken, "/pieces").andExpect(jsonPath("$.total").value(0));
        query(otherToken, "/pieces/" + ownPiece).andExpect(status().isNotFound());
        upload("PATCH", otherToken, "/pieces/" + ownPiece + "/availability", "{\"available\":false}")
                .andExpect(status().isNotFound());
        mvc.perform(delete("/pieces/" + ownPiece).header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
        // a category from another account cannot be used
        upload("POST", otherToken, "/pieces", "{\"categoryId\":" + blouse + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CATALOG_INVALID"))
                .andExpect(jsonPath("$.field").value("categoryId"));
        query(ownerToken, "/pieces/" + ownPiece).andExpect(status().isOk());
    }

    @Test
    void deactivatedCatalogStaysOnOldPieceButNotOnNewOne() throws Exception {
        String token = register();
        long blouse = idOf(token, "categories", "Blusa");
        long blue = idOf(token, "colors", "Azul");
        long oldOne = createPiece(token, "{\"categoryId\":" + blouse + ",\"primaryColorId\":" + blue + "}");

        upload("PATCH", token, "/catalogs/colors/" + blue + "/active", "{\"active\":false}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));

        query(token, "/catalogs/colors").andExpect(jsonPath("$.length()").value(18));
        query(token, "/catalogs/colors?includeInactiveOnes=true").andExpect(jsonPath("$.length()").value(19));
        query(token, "/pieces/" + oldOne).andExpect(jsonPath("$.primaryColorId").value((int) blue));
        // editing the old piece while keeping the disabled value is allowed
        upload("PUT", token, "/pieces/" + oldOne, "{\"name\":\"Blusa\",\"categoryId\":" + blouse
                + ",\"primaryColorId\":" + blue + "}").andExpect(status().isOk());
        // a new piece cannot pick a disabled value
        upload("POST", token, "/pieces", "{\"categoryId\":" + blouse + ",\"primaryColorId\":" + blue + "}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("primaryColorId"));
    }

    @Test
    void createsAndRenamesCatalogValuesWithoutDuplicates() throws Exception {
        String token = register();

        String created = upload("POST", token, "/catalogs/fabrics", "{\"name\":\"Cetim\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();
        upload("POST", token, "/catalogs/fabrics", "{\"name\":\"cetim\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATALOG_DUPLICATE"));
        upload("PUT", token, "/catalogs/fabrics/" + id, "{\"name\":\"Cetim de seda\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Cetim de seda"));

        upload("POST", token, "/catalogs/colors", "{\"name\":\"Turquesa\",\"hex\":\"#40E0D0\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.neutral").value(false));
        upload("POST", token, "/catalogs/colors", "{\"name\":\"Errada\",\"hex\":\"azul\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("hex"));
        upload("POST", token, "/catalogs/categories", "{\"name\":\"Kimono\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("defaultSlot"));
        upload("POST", token, "/catalogs/categories", "{\"name\":\"Kimono\",\"defaultSlot\":\"TERCEIRA_PECA\"}")
                .andExpect(status().isCreated());
        query(token, "/catalogs/inexistente").andExpect(status().isNotFound());
        // real deletion is allowed now (no piece using it); what is in use is covered by the deletion test
        mvc.perform(delete("/catalogs/fabrics/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void pieceAcceptsAnOptionalSecondaryFabric() throws Exception {
        String token = register();
        long blouse = idOf(token, "categories", "Blusa");
        long cotton = idOf(token, "fabrics", "Algodão");
        long linen = idOf(token, "fabrics", "Linho");
        String both = "{\"categoryId\":" + blouse + ",\"fabricId\":" + cotton + ",\"secondaryFabricId\":" + linen + "}";

        long id = createPiece(token, both);
        query(token, "/pieces/" + id)
                .andExpect(jsonPath("$.fabricId").value(cotton))
                .andExpect(jsonPath("$.secondaryFabricId").value(linen));
        query(token, "/pieces?fabric=" + linen).andExpect(jsonPath("$.total").value(1));
        mvc.perform(delete("/catalogs/fabrics/" + linen).header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        upload("POST", token, "/pieces", "{\"categoryId\":" + blouse + ",\"secondaryFabricId\":" + linen + "}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("secondaryFabricId"));
        upload("PUT", token, "/pieces/" + id,
                "{\"categoryId\":" + blouse + ",\"fabricId\":" + linen + ",\"secondaryFabricId\":" + linen + "}")
                .andExpect(status().isBadRequest());
        upload("PUT", token, "/pieces/" + id, "{\"categoryId\":" + blouse + ",\"fabricId\":" + cotton + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.secondaryFabricId").doesNotExist());
    }

    @Test
    void newSleeveGetsNextOrderAutomatically() throws Exception {
        String token = register();
        upload("POST", token, "/catalogs/sleeve-lengths", "{\"name\":\"Ombro a ombro\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.order").value(6));
    }

    @Test
    void markingUsedMakesUnavailableAndCountsUse() throws Exception {
        String token = register();
        long blouse = idOf(token, "categories", "Blusa");
        long id = createPiece(token, "{\"categoryId\":" + blouse + "}");

        upload("PATCH", token, "/pieces/" + id + "/availability", "{\"available\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.timesUsed").value(1))
                .andExpect(jsonPath("$.lastUse").exists());
        // repeating "used" does not count again
        upload("PATCH", token, "/pieces/" + id + "/availability", "{\"available\":false}")
                .andExpect(jsonPath("$.timesUsed").value(1));
        upload("PATCH", token, "/pieces/" + id + "/availability", "{\"available\":true}")
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.timesUsed").value(1));

        query(token, "/pieces?available=true").andExpect(jsonPath("$.total").value(1));
        upload("PATCH", token, "/pieces/" + id + "/availability", "{\"available\":false}");
        query(token, "/pieces?available=true").andExpect(jsonPath("$.total").value(0));
        query(token, "/pieces").andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void editAndDeletePiece() throws Exception {
        String token = register();
        long blouse = idOf(token, "categories", "Blusa");
        long id = createPiece(token, "{\"name\":\"Antes\",\"categoryId\":" + blouse + "}");

        upload("PUT", token, "/pieces/" + id, "{\"name\":\"Depois\",\"categoryId\":" + blouse
                + ",\"formality\":4,\"brand\":\"Zara\",\"wornAlone\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Depois"))
                .andExpect(jsonPath("$.formality").value(4))
                .andExpect(jsonPath("$.wornAlone").value(false));
        mvc.perform(delete("/pieces/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        query(token, "/pieces/" + id).andExpect(status().isNotFound());
    }

    @Test
    void inputValidationReturnsStandardError() throws Exception {
        String token = register();
        long blouse = idOf(token, "categories", "Blusa");

        upload("POST", token, "/pieces", "{\"categoryId\":" + blouse + ",\"formality\":9}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.field").value("formality"));
        upload("POST", token, "/pieces", "{\"name\":\"sem categoria\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("categoryId"));
        upload("POST", token, "/pieces", "{\"categoryId\":" + blouse + ",\"slot\":\"INEXISTENTE\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION"));
        upload("POST", token, "/pieces", "{\"categoryId\":" + blouse + ",\"tagIds\":[999999]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TAG_INVALID"));
    }

    @Test
    void tagWithSameNameIsIdempotent() throws Exception {
        String token = register();
        upload("POST", token, "/tags", "{\"name\":\"plissada\"}").andExpect(status().isCreated());
        upload("POST", token, "/tags", "{\"name\":\"Plissada\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("plissada"));
        String body = query(token, "/tags").andReturn().getResponse().getContentAsString();
        assertTrue(((List<?>) JsonPath.read(body, "$")).size() == 1);
    }

    @Test
    void occasionIsEditableWithBannedCategories() throws Exception {
        String token = register();
        long pants = idOf(token, "categories", "Calça");
        String created = upload("POST", token, "/occasions", "{\"name\":\"Formatura\",\"minimumFormality\":5,"
                + "\"requiresClosedFootwear\":true,\"bannedCategoryIds\":[" + pants + "]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bannedCategoryIds[0]").value((int) pants))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        upload("PUT", token, "/occasions/" + id, "{\"name\":\"Formatura\",\"minimumFormality\":4,"
                + "\"bannedCategoryIds\":[]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimumFormality").value(4))
                .andExpect(jsonPath("$.bannedCategoryIds").isEmpty());
        upload("PATCH", token, "/occasions/" + id + "/active", "{\"active\":false}").andExpect(status().isOk());
        query(token, "/occasions").andExpect(jsonPath("$.length()").value(5));
        upload("POST", token, "/occasions", "{\"name\":\"X\",\"minimumFormality\":7}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("minimumFormality"));
    }
}
