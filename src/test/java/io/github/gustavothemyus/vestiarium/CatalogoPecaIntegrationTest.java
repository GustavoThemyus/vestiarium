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
class CatalogoPecaIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    // ---------- helpers ----------

    private String registrar() throws Exception {
        String email = UUID.randomUUID() + "@teste.com";
        String corpo = mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fernanda\",\"email\":\"" + email + "\",\"senha\":\"senha1234\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.token");
    }

    private ResultActions consultar(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private ResultActions enviar(String metodo, String token, String url, String json) throws Exception {
        var req = switch (metodo) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            default -> patch(url);
        };
        return mvc.perform(req.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long idDe(String token, String rota, String nome) throws Exception {
        String corpo = consultar(token, "/catalogos/" + rota + "?incluirInativos=true").andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(corpo, "$[?(@.nome=='" + nome + "')].id");
        return ids.get(0).longValue();
    }

    private long criarPeca(String token, String json) throws Exception {
        String corpo = enviar("POST", token, "/pecas", json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(corpo, "$.id")).longValue();
    }

    // ---------- testes ----------

    @Test
    void contaNovaJaTemCoresEstampasEMangaNaoSeEnquadra() throws Exception {
        String token = registrar();

        consultar(token, "/catalogos/cores")
                .andExpect(jsonPath("$[?(@.nome=='Cinza claro')].neutra").value(true))
                .andExpect(jsonPath("$[?(@.nome=='Grafite')].neutra").value(true))
                .andExpect(jsonPath("$[?(@.nome=='Rosé')].neutra").value(false))
                .andExpect(jsonPath("$[?(@.nome=='Rosé')].hex").value("#E3AEA9"));
        consultar(token, "/catalogos/estampas")
                .andExpect(jsonPath("$[?(@.nome=='Lisa')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.nome=='Mesclada')]").isNotEmpty());
        consultar(token, "/catalogos/tecidos")
                .andExpect(jsonPath("$[?(@.nome=='Couro legítimo')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.nome=='Couro sintético')]").isNotEmpty());
        // "Não se enquadra" fica depois de "Longa" (a lista de manga segue a ordem dela)
        consultar(token, "/catalogos/comprimentos-manga")
                .andExpect(jsonPath("$[0].nome").value("Sem manga"))
                .andExpect(jsonPath("$[4].nome").value("Não se enquadra"))
                .andExpect(jsonPath("$[4].ordem").value(5));
    }

    @Test
    void sozinhaNaoSeAplicaFicaGuardadoENuncaViraPedeTerceiraPeca() throws Exception {
        String token = registrar();
        long calca = idDe(token, "categorias", "Calça");

        // mesmo que o app mande vesteSozinha=false junto, "nao se aplica" prevalece
        long id = criarPeca(token, "{\"categoriaId\":" + calca + ",\"sozinhaNaoSeAplica\":true,\"vesteSozinha\":false}");
        consultar(token, "/pecas/" + id)
                .andExpect(jsonPath("$.sozinhaNaoSeAplica").value(true))
                .andExpect(jsonPath("$.vesteSozinha").value(true));

        long blusa = idDe(token, "categorias", "Blusa");
        long outra = criarPeca(token, "{\"categoriaId\":" + blusa + "}");
        consultar(token, "/pecas/" + outra)
                .andExpect(jsonPath("$.sozinhaNaoSeAplica").value(false))
                .andExpect(jsonPath("$.vesteSozinha").value(true));

        enviar("PUT", token, "/pecas/" + id, "{\"categoriaId\":" + calca + ",\"sozinhaNaoSeAplica\":false}")
                .andExpect(jsonPath("$.sozinhaNaoSeAplica").value(false));
    }

    @Test
    void registroCriaCatalogosInicialPreferenciasEBolsaSeparadaDeAcessorio() throws Exception {
        String token = registrar();

        consultar(token, "/catalogos/cores").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(19));
        consultar(token, "/catalogos/categorias")
                .andExpect(jsonPath("$[?(@.nome=='Bolsa')].slotPadrao").value("BOLSA"))
                .andExpect(jsonPath("$[?(@.nome=='Cinto')].slotPadrao").value("ACESSORIO"))
                .andExpect(jsonPath("$[?(@.nome=='Blazer')].slotPadrao").value("TERCEIRA_PECA"));

        long camiseta = idDe(token, "categorias", "Camiseta");
        consultar(token, "/ocasioes")
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[?(@.nome=='Escritório')].formalidadeMinima").value(3))
                .andExpect(jsonPath("$[?(@.nome=='Escritório')].exigeCalcadoFechado").value(true))
                .andExpect(jsonPath("$[?(@.nome=='Escritório')].categoriasProibidasIds[0]").value((int) camiseta));
    }

    @Test
    void gostoDaFernandaVemGravadoComoPreferenciaManual() throws Exception {
        String token = registrar();
        long preto = idDe(token, "cores", "Preto");
        long vermelho = idDe(token, "cores", "Vermelho");

        long total = jdbc.sql("SELECT count(*) FROM preferencia_cor p WHERE p.cor_a_id IN (:ids) AND origem = 'MANUAL'")
                .param("ids", List.of(preto, vermelho)).query(Long.class).single();
        assertEquals(1, total);
        String veredito = jdbc.sql("SELECT veredito FROM preferencia_cor WHERE cor_a_id = :a AND cor_b_id = :b")
                .param("a", Math.min(preto, vermelho)).param("b", Math.max(preto, vermelho))
                .query(String.class).single();
        assertEquals("NAO_COMBINA", veredito);
    }

    @Test
    void cadastroRapidoSoComCategoriaUsaSlotPadrao() throws Exception {
        String token = registrar();
        long blusa = idDe(token, "categorias", "Blusa");
        long bolsa = idDe(token, "categorias", "Bolsa");

        enviar("POST", token, "/pecas", "{\"categoriaId\":" + blusa + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slot").value("TOPO"))
                .andExpect(jsonPath("$.disponivel").value(true))
                .andExpect(jsonPath("$.vezesUsada").value(0));
        enviar("POST", token, "/pecas", "{\"categoriaId\":" + bolsa + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slot").value("BOLSA"));
    }

    @Test
    void filtrosEmCamadasAcumulam() throws Exception {
        String token = registrar();
        long blusa = idDe(token, "categorias", "Blusa");
        long calca = idDe(token, "categorias", "Calça");
        long branco = idDe(token, "cores", "Branco");
        long azul = idDe(token, "cores", "Azul");

        String etiqueta = enviar("POST", token, "/etiquetas", "{\"nome\":\"queridinha\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long queridinha = ((Number) JsonPath.read(etiqueta, "$.id")).longValue();

        criarPeca(token, "{\"nome\":\"Blusa de seda\",\"categoriaId\":" + blusa + ",\"corPrimariaId\":" + branco
                + ",\"formalidade\":4,\"etiquetaIds\":[" + queridinha + "]}");
        criarPeca(token, "{\"nome\":\"Blusa jeans\",\"categoriaId\":" + blusa + ",\"corPrimariaId\":" + azul
                + ",\"formalidade\":2}");
        long calcaBranca = criarPeca(token, "{\"categoriaId\":" + calca + ",\"corPrimariaId\":" + branco
                + ",\"formalidade\":3}");

        consultar(token, "/pecas").andExpect(jsonPath("$.total").value(3));
        consultar(token, "/pecas?categoria=" + blusa).andExpect(jsonPath("$.total").value(2));
        consultar(token, "/pecas?categoria=" + blusa + "&corPrimaria=" + branco).andExpect(jsonPath("$.total").value(1));
        consultar(token, "/pecas?corPrimaria=" + branco + "&formalidadeMin=3&formalidadeMax=3")
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value((int) calcaBranca));
        consultar(token, "/pecas?etiquetas=" + queridinha).andExpect(jsonPath("$.total").value(1));
        consultar(token, "/pecas?busca=queridinha").andExpect(jsonPath("$.total").value(1));
        consultar(token, "/pecas?busca=JEANS").andExpect(jsonPath("$.total").value(1));
        consultar(token, "/pecas?categoria=" + calca + "&etiquetas=" + queridinha).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void usuarioNaoEnxergaNemUsaDadosDeOutraConta() throws Exception {
        String donaToken = registrar();
        String outraToken = registrar();
        long blusa = idDe(donaToken, "categorias", "Blusa");
        long pecaDela = criarPeca(donaToken, "{\"categoriaId\":" + blusa + "}");

        consultar(outraToken, "/pecas").andExpect(jsonPath("$.total").value(0));
        consultar(outraToken, "/pecas/" + pecaDela).andExpect(status().isNotFound());
        enviar("PATCH", outraToken, "/pecas/" + pecaDela + "/disponibilidade", "{\"disponivel\":false}")
                .andExpect(status().isNotFound());
        mvc.perform(delete("/pecas/" + pecaDela).header("Authorization", "Bearer " + outraToken))
                .andExpect(status().isNotFound());
        // categoria de outra conta nao pode ser usada
        enviar("POST", outraToken, "/pecas", "{\"categoriaId\":" + blusa + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CATALOGO_INVALIDO"))
                .andExpect(jsonPath("$.campo").value("categoriaId"));
        consultar(donaToken, "/pecas/" + pecaDela).andExpect(status().isOk());
    }

    @Test
    void catalogoDesativadoContinuaValendoNaPecaAntigaMasNaoEmPecaNova() throws Exception {
        String token = registrar();
        long blusa = idDe(token, "categorias", "Blusa");
        long azul = idDe(token, "cores", "Azul");
        long antiga = criarPeca(token, "{\"categoriaId\":" + blusa + ",\"corPrimariaId\":" + azul + "}");

        enviar("PATCH", token, "/catalogos/cores/" + azul + "/ativo", "{\"ativo\":false}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false));

        consultar(token, "/catalogos/cores").andExpect(jsonPath("$.length()").value(18));
        consultar(token, "/catalogos/cores?incluirInativos=true").andExpect(jsonPath("$.length()").value(19));
        consultar(token, "/pecas/" + antiga).andExpect(jsonPath("$.corPrimariaId").value((int) azul));
        // editar a peca antiga mantendo o valor desativado e permitido
        enviar("PUT", token, "/pecas/" + antiga, "{\"nome\":\"Blusa\",\"categoriaId\":" + blusa
                + ",\"corPrimariaId\":" + azul + "}").andExpect(status().isOk());
        // peca nova nao pode escolher valor desativado
        enviar("POST", token, "/pecas", "{\"categoriaId\":" + blusa + ",\"corPrimariaId\":" + azul + "}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("corPrimariaId"));
    }

    @Test
    void elaCriaERenomeiaValoresDeCatalogoSemDuplicar() throws Exception {
        String token = registrar();

        String criada = enviar("POST", token, "/catalogos/tecidos", "{\"nome\":\"Cetim\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(criada, "$.id")).longValue();
        enviar("POST", token, "/catalogos/tecidos", "{\"nome\":\"cetim\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("CATALOGO_DUPLICADO"));
        enviar("PUT", token, "/catalogos/tecidos/" + id, "{\"nome\":\"Cetim de seda\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Cetim de seda"));

        enviar("POST", token, "/catalogos/cores", "{\"nome\":\"Turquesa\",\"hex\":\"#40E0D0\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.neutra").value(false));
        enviar("POST", token, "/catalogos/cores", "{\"nome\":\"Errada\",\"hex\":\"azul\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("hex"));
        enviar("POST", token, "/catalogos/categorias", "{\"nome\":\"Kimono\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("slotPadrao"));
        enviar("POST", token, "/catalogos/categorias", "{\"nome\":\"Kimono\",\"slotPadrao\":\"TERCEIRA_PECA\"}")
                .andExpect(status().isCreated());
        consultar(token, "/catalogos/inexistente").andExpect(status().isNotFound());
        // apagar de verdade passou a valer (sem peca usando); o que ja esta em uso fica no teste de exclusao
        mvc.perform(delete("/catalogos/tecidos/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void mangaNovaGanhaProximaOrdemAutomaticamente() throws Exception {
        String token = registrar();
        enviar("POST", token, "/catalogos/comprimentos-manga", "{\"nome\":\"Ombro a ombro\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.ordem").value(6));
    }

    @Test
    void marcarComoUsadaDeixaIndisponivelEContaUsoSemDesfazerAoDesmarcar() throws Exception {
        String token = registrar();
        long blusa = idDe(token, "categorias", "Blusa");
        long id = criarPeca(token, "{\"categoriaId\":" + blusa + "}");

        enviar("PATCH", token, "/pecas/" + id + "/disponibilidade", "{\"disponivel\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponivel").value(false))
                .andExpect(jsonPath("$.vezesUsada").value(1))
                .andExpect(jsonPath("$.ultimoUso").exists());
        // repetir "usada" nao conta de novo
        enviar("PATCH", token, "/pecas/" + id + "/disponibilidade", "{\"disponivel\":false}")
                .andExpect(jsonPath("$.vezesUsada").value(1));
        enviar("PATCH", token, "/pecas/" + id + "/disponibilidade", "{\"disponivel\":true}")
                .andExpect(jsonPath("$.disponivel").value(true))
                .andExpect(jsonPath("$.vezesUsada").value(1));

        consultar(token, "/pecas?disponivel=true").andExpect(jsonPath("$.total").value(1));
        enviar("PATCH", token, "/pecas/" + id + "/disponibilidade", "{\"disponivel\":false}");
        consultar(token, "/pecas?disponivel=true").andExpect(jsonPath("$.total").value(0));
        consultar(token, "/pecas").andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void editarEExcluirPeca() throws Exception {
        String token = registrar();
        long blusa = idDe(token, "categorias", "Blusa");
        long id = criarPeca(token, "{\"nome\":\"Antes\",\"categoriaId\":" + blusa + "}");

        enviar("PUT", token, "/pecas/" + id, "{\"nome\":\"Depois\",\"categoriaId\":" + blusa
                + ",\"formalidade\":4,\"marca\":\"Zara\",\"vesteSozinha\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Depois"))
                .andExpect(jsonPath("$.formalidade").value(4))
                .andExpect(jsonPath("$.vesteSozinha").value(false));
        mvc.perform(delete("/pecas/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        consultar(token, "/pecas/" + id).andExpect(status().isNotFound());
    }

    @Test
    void validacaoDeEntradaDevolveErroPadronizado() throws Exception {
        String token = registrar();
        long blusa = idDe(token, "categorias", "Blusa");

        enviar("POST", token, "/pecas", "{\"categoriaId\":" + blusa + ",\"formalidade\":9}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.campo").value("formalidade"));
        enviar("POST", token, "/pecas", "{\"nome\":\"sem categoria\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("categoriaId"));
        enviar("POST", token, "/pecas", "{\"categoriaId\":" + blusa + ",\"slot\":\"INEXISTENTE\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("VALIDACAO"));
        enviar("POST", token, "/pecas", "{\"categoriaId\":" + blusa + ",\"etiquetaIds\":[999999]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("ETIQUETA_INVALIDA"));
    }

    @Test
    void etiquetaComMesmoNomeEIdempotente() throws Exception {
        String token = registrar();
        enviar("POST", token, "/etiquetas", "{\"nome\":\"plissada\"}").andExpect(status().isCreated());
        enviar("POST", token, "/etiquetas", "{\"nome\":\"Plissada\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("plissada"));
        String corpo = consultar(token, "/etiquetas").andReturn().getResponse().getContentAsString();
        assertTrue(((List<?>) JsonPath.read(corpo, "$")).size() == 1);
    }

    @Test
    void ocasiaoEditavelComCategoriasProibidas() throws Exception {
        String token = registrar();
        long calca = idDe(token, "categorias", "Calça");
        String criada = enviar("POST", token, "/ocasioes", "{\"nome\":\"Formatura\",\"formalidadeMinima\":5,"
                + "\"exigeCalcadoFechado\":true,\"categoriasProibidasIds\":[" + calca + "]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoriasProibidasIds[0]").value((int) calca))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(criada, "$.id")).longValue();

        enviar("PUT", token, "/ocasioes/" + id, "{\"nome\":\"Formatura\",\"formalidadeMinima\":4,"
                + "\"categoriasProibidasIds\":[]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formalidadeMinima").value(4))
                .andExpect(jsonPath("$.categoriasProibidasIds").isEmpty());
        enviar("PATCH", token, "/ocasioes/" + id + "/ativo", "{\"ativo\":false}").andExpect(status().isOk());
        consultar(token, "/ocasioes").andExpect(jsonPath("$.length()").value(5));
        enviar("POST", token, "/ocasioes", "{\"nome\":\"X\",\"formalidadeMinima\":7}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("formalidadeMinima"));
    }
}
