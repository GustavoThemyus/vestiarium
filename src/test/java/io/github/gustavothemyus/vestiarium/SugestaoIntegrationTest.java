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

/** Fase 3: POST /sugestoes com a conta de seed (Escritório frio e formal, Faculdade quente). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class SugestaoIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    // ---------- helpers ----------

    private String registrar() throws Exception {
        String corpo = mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fernanda\",\"email\":\"" + UUID.randomUUID()
                                + "@teste.com\",\"senha\":\"senha1234\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.token");
    }

    private ResultActions consultar(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private ResultActions enviar(String token, String url, String json) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long idDe(String token, String rota, String nome) throws Exception {
        String corpo = consultar(token, "/catalogos/" + rota).andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(corpo, "$[?(@.nome=='" + nome + "')].id");
        return ids.get(0).longValue();
    }

    private long ocasiao(String token, String nome) throws Exception {
        String corpo = consultar(token, "/ocasioes").andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(corpo, "$[?(@.nome=='" + nome + "')].id");
        return ids.get(0).longValue();
    }

    private long peca(String token, String categoria, String cor, int formalidade, int faixa) throws Exception {
        String corpo = enviar(token, "/pecas", "{\"categoriaId\":" + idDe(token, "categorias", categoria)
                + ",\"corPrimariaId\":" + idDe(token, "cores", cor) + ",\"formalidade\":" + formalidade
                + ",\"faixaTermica\":" + faixa + ",\"nome\":\"" + categoria + " " + cor.toLowerCase() + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(corpo, "$.id")).longValue();
    }

    private String sugerir(String token, String json) throws Exception {
        return enviar(token, "/sugestoes", json).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** Guarda-roupa de teste: tem camiseta, sandália, par preto+vermelho e uma peça pesada demais para a faculdade. */
    private record Armario(long blusaBranca, long blusaPreta, long blusaPesada, long camiseta, long calcaMarinho,
                           long calcaVermelha, long tenis, long sandalia, long cardiga, long bolsa) {
    }

    private Armario armario(String token) throws Exception {
        return new Armario(peca(token, "Blusa", "Branco", 3, 1), peca(token, "Blusa", "Preto", 3, 1),
                peca(token, "Suéter", "Azul", 3, 5), peca(token, "Camiseta", "Cinza", 2, 1),
                peca(token, "Calça", "Azul-marinho", 3, 2), peca(token, "Calça", "Vermelho", 3, 2),
                peca(token, "Tênis", "Branco", 3, 2), peca(token, "Sandália", "Bege", 3, 1),
                peca(token, "Cardigã", "Vinho", 3, 3), peca(token, "Bolsa", "Marrom", 3, 2));
    }

    private List<List<Number>> idsDosLooks(String corpo) {
        int n = ((List<?>) JsonPath.read(corpo, "$.looks")).size();
        return java.util.stream.IntStream.range(0, n)
                .mapToObj(i -> (List<Number>) JsonPath.<List<Number>>read(corpo, "$.looks[" + i + "].itens[*].id"))
                .toList();
    }

    private boolean contem(List<Number> ids, long id) {
        return ids.stream().anyMatch(n -> n.longValue() == id);
    }

    // ---------- testes ----------

    @Test
    void escritorioMaisFaculdadeSoRecebeLookQueAtendeOsDoisAoMesmoTempo() throws Exception {
        String token = registrar();
        Armario a = armario(token);
        long escritorio = ocasiao(token, "Escritório");
        long faculdade = ocasiao(token, "Faculdade");

        String corpo = sugerir(token, "{\"ocasiaoIds\":[" + escritorio + "," + faculdade + "]}");
        List<List<Number>> looks = idsDosLooks(corpo);

        assertFalse(looks.isEmpty(), corpo);
        assertTrue(looks.size() <= 5);
        for (List<Number> ids : looks) {
            assertFalse(contem(ids, a.camiseta()), "camiseta é proibida no escritório (RN-10)");
            assertFalse(contem(ids, a.sandalia()), "escritório exige calçado fechado (RN-10)");
            assertFalse(contem(ids, a.blusaPesada()), "base pesada não aguenta a faculdade (RN-14)");
            assertFalse(contem(ids, a.blusaPreta()) && contem(ids, a.calcaVermelha()), "preto com vermelho (RN-20)");
            assertTrue(contem(ids, a.cardiga()), "a terceira peça faz a ponte térmica (RN-24)");
        }
        assertTrue(((List<?>) JsonPath.read(corpo, "$.looks[?(@.comTerceiraPeca==false)]")).isEmpty());
        // as duas faixas são calculadas e exibidas (RN-13)
        assertTrue(((Number) JsonPath.read(corpo, "$.looks[0].faixaSemTerceira")).intValue() <= 3);
        assertTrue(((Number) JsonPath.read(corpo, "$.looks[0].faixaComTerceira")).intValue() >= 4);
    }

    @Test
    void gostoDeCorDoSeedAparecePontuadoEComMotivo() throws Exception {
        String token = registrar();
        armario(token);
        long faculdade = ocasiao(token, "Faculdade");

        // seed: branco com azul COMBINA (+3). Calça azul-marinho não conta; blusa branca com tênis branco, sem par.
        peca(token, "Calça", "Azul", 3, 2);
        String corpo = sugerir(token, "{\"ocasiaoIds\":[" + faculdade + "]}");

        List<String> motivos = JsonPath.read(corpo, "$.looks[*].motivos[*]");
        assertTrue(motivos.stream().anyMatch(m -> m.contains("Branco com Azul") && m.contains("+3")), motivos.toString());
    }

    @Test
    void vereditoNaoCombinaImpedeOParNaSugestao() throws Exception {
        String token = registrar();
        Armario a = armario(token);
        long faculdade = ocasiao(token, "Faculdade");
        enviar(token, "/vereditos", "{\"pecaAId\":" + a.blusaBranca() + ",\"pecaBId\":" + a.calcaMarinho()
                + ",\"veredito\":\"NAO_COMBINA\"}").andExpect(status().isOk());

        for (List<Number> ids : idsDosLooks(sugerir(token, "{\"ocasiaoIds\":[" + faculdade + "]}"))) {
            assertFalse(contem(ids, a.blusaBranca()) && contem(ids, a.calcaMarinho()), "RN-16");
        }
    }

    @Test
    void pecaIndisponivelNuncaEhSugeridaEFixarUmaIndisponivelDa422() throws Exception {
        String token = registrar();
        Armario a = armario(token);
        long faculdade = ocasiao(token, "Faculdade");
        mvc.perform(patch("/pecas/" + a.tenis() + "/disponibilidade").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"disponivel\":false}")).andExpect(status().isOk());

        for (List<Number> ids : idsDosLooks(sugerir(token, "{\"ocasiaoIds\":[" + faculdade + "]}"))) {
            assertFalse(contem(ids, a.tenis()), "RN-05");
        }
        enviar(token, "/sugestoes", "{\"ocasiaoIds\":[" + faculdade + "],\"pecaFixaIds\":[" + a.tenis() + "]}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("PECA_INDISPONIVEL"));
    }

    @Test
    void restricoesFixarExcluirEExigirTerceiraPeca() throws Exception {
        String token = registrar();
        Armario a = armario(token);
        long casa = ocasiao(token, "Casa");

        List<List<Number>> fixa = idsDosLooks(sugerir(token,
                "{\"ocasiaoIds\":[" + casa + "],\"pecaFixaIds\":[" + a.blusaBranca() + "]}"));
        assertFalse(fixa.isEmpty());
        fixa.forEach(ids -> assertTrue(contem(ids, a.blusaBranca())));

        List<List<Number>> semCardiga = idsDosLooks(sugerir(token,
                "{\"ocasiaoIds\":[" + casa + "],\"excluirCategoriaIds\":[" + idDe(token, "categorias", "Cardigã") + "]}"));
        semCardiga.forEach(ids -> assertFalse(contem(ids, a.cardiga())));

        String exigida = sugerir(token, "{\"ocasiaoIds\":[" + casa + "],\"exigirTerceiraPeca\":true}");
        assertTrue(((List<?>) JsonPath.read(exigida, "$.looks[?(@.comTerceiraPeca==false)]")).isEmpty());
    }

    @Test
    void climaPrevistoEmDiaQuenteTiraPecaPesadaEEmDiaFrioPedeTerceiraPeca() throws Exception {
        String token = registrar();
        Armario a = armario(token);
        long casa = ocasiao(token, "Casa");

        // 31 °C: sem o suéter faixa 5 (RF-25)
        String quente = sugerir(token, "{\"ocasiaoIds\":[" + casa + "],\"temperaturaMaximaC\":31,\"temperaturaMinimaC\":22}");
        assertFalse(idsDosLooks(quente).isEmpty());
        idsDosLooks(quente).forEach(ids -> assertFalse(contem(ids, a.blusaPesada()), "suéter em dia de 31 °C"));
        assertTrue(((String) JsonPath.read(quente, "$.clima")).contains("31"));

        // mínima de 10 °C: todo look sai com terceira peça
        String frio = sugerir(token, "{\"ocasiaoIds\":[" + casa + "],\"temperaturaMaximaC\":20,\"temperaturaMinimaC\":10}");
        assertFalse(idsDosLooks(frio).isEmpty());
        // frio exige faixa efetiva >= 4: ou a base já é quente (suéter) ou a terceira peça completa
        assertTrue(((List<?>) JsonPath.read(frio, "$.looks[?(@.comTerceiraPeca==false && @.faixaSemTerceira<4)]"))
                .isEmpty(), "look sem terceira peça só passa se a base já aguenta o frio");
        assertTrue(((List<?>) JsonPath.read(frio, "$.looks[?(@.comTerceiraPeca==true && @.faixaComTerceira<4)]"))
                .isEmpty());
        // dia ameno e sem previsão não mudam nada
        assertTrue(((String) JsonPath.read(sugerir(token,
                "{\"ocasiaoIds\":[" + casa + "],\"temperaturaMaximaC\":24,\"temperaturaMinimaC\":18}"), "$.clima"))
                .contains("ameno"));
        assertNull(JsonPath.<String>read(sugerir(token, "{\"ocasiaoIds\":[" + casa + "]}"), "$.clima"));
    }

    @Test
    void calcadoAbertoVemDoCampoDaCategoriaEnaoDoNome() throws Exception {
        String token = registrar();
        Armario a = armario(token);
        long escritorio = ocasiao(token, "Escritório");

        // categoria com nome que o app nunca reconheceria, marcada como aberta por ela
        enviar(token, "/catalogos/categorias", "{\"nome\":\"Salto vazado\",\"slotPadrao\":\"CALCADO\",\"calcadoAberto\":true}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.calcadoAberto").value(true));
        long vazado = peca(token, "Salto vazado", "Preto", 3, 1);
        String fixaVazado = sugerir(token, "{\"ocasiaoIds\":[" + escritorio + "],\"pecaFixaIds\":[" + vazado + "]}");
        assertTrue(idsDosLooks(fixaVazado).isEmpty(), "calçado marcado como aberto não serve para o escritório");

        // a Sandália do seed vem marcada como aberta; desmarcar libera
        long catSandalia = idDe(token, "categorias", "Sandália");
        String fixaSandalia = "{\"ocasiaoIds\":[" + escritorio + "],\"pecaFixaIds\":[" + a.sandalia() + "]}";
        assertTrue(idsDosLooks(sugerir(token, fixaSandalia)).isEmpty());
        mvc.perform(put("/catalogos/categorias/" + catSandalia).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Sandália\",\"slotPadrao\":\"CALCADO\",\"calcadoAberto\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.calcadoAberto").value(false));
        assertFalse(idsDosLooks(sugerir(token, fixaSandalia)).isEmpty(), "sandália marcada como fechada passa");
    }

    @Test
    void calcadoAbertoSoValeParaCategoriaDeCalcado() throws Exception {
        String token = registrar();
        enviar(token, "/catalogos/categorias", "{\"nome\":\"Colete\",\"slotPadrao\":\"TERCEIRA_PECA\",\"calcadoAberto\":true}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.calcadoAberto").value(false));
        String categorias = consultar(token, "/catalogos/categorias").andReturn().getResponse().getContentAsString();
        assertEquals(true, JsonPath.<List<Boolean>>read(categorias, "$[?(@.nome=='Sandália')].calcadoAberto").get(0));
        assertEquals(false, JsonPath.<List<Boolean>>read(categorias, "$[?(@.nome=='Tênis')].calcadoAberto").get(0));
    }

    @Test
    void acessoriosEntramNoLookPorPadraoEFicamForaQuandoElaDesliga() throws Exception {
        String token = registrar();
        armario(token);
        long casa = ocasiao(token, "Casa");
        peca(token, "Colar", "Marrom", 3, 1);
        peca(token, "Óculos", "Preto", 3, 1);
        peca(token, "Cinto", "Marrom", 3, 1);

        String com = sugerir(token, "{\"ocasiaoIds\":[" + casa + "]}");
        assertFalse(((List<?>) JsonPath.read(com, "$.looks[?(@.itens[?(@.slot=='ACESSORIO')])]")).isEmpty(),
                "por padrão os acessórios completam o look");
        int quantosLooks = ((List<?>) JsonPath.read(com, "$.looks")).size();
        for (int i = 0; i < quantosLooks; i++) {
            int acessorios = ((List<?>) JsonPath.read(com, "$.looks[" + i + "].itens[?(@.slot=='ACESSORIO')]")).size();
            assertTrue(acessorios <= 2, "no máximo 2 acessórios sugeridos");
        }

        String sem = sugerir(token, "{\"ocasiaoIds\":[" + casa + "],\"incluirAcessorios\":false}");
        assertTrue(((List<?>) JsonPath.read(sem, "$.looks[*].itens[?(@.slot=='ACESSORIO')]")).isEmpty());
    }

    @Test
    void semPecasDevolveListaVaziaComAvisoEmVezDeErro() throws Exception {
        String token = registrar();
        long casa = ocasiao(token, "Casa");

        String corpo = sugerir(token, "{\"ocasiaoIds\":[" + casa + "]}");

        assertEquals(0, ((List<?>) JsonPath.read(corpo, "$.looks")).size());
        assertFalse(((List<?>) JsonPath.read(corpo, "$.avisos")).isEmpty());
    }

    @Test
    void validacaoEIsolamentoEntreUsuarios() throws Exception {
        String dona = registrar();
        String outra = registrar();
        Armario a = armario(dona);
        long ocasiaoDaDona = ocasiao(dona, "Casa");
        long ocasiaoDaOutra = ocasiao(outra, "Casa");

        enviar(dona, "/sugestoes", "{\"ocasiaoIds\":[]}").andExpect(status().isBadRequest());
        mvc.perform(post("/sugestoes").contentType(MediaType.APPLICATION_JSON).content("{\"ocasiaoIds\":[1]}"))
                .andExpect(status().isUnauthorized());
        // ocasião e peça de outra conta não existem para quem pergunta (RNF-06)
        enviar(outra, "/sugestoes", "{\"ocasiaoIds\":[" + ocasiaoDaDona + "]}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("OCASIAO_NAO_ENCONTRADA"));
        enviar(outra, "/sugestoes", "{\"ocasiaoIds\":[" + ocasiaoDaOutra + "],\"pecaFixaIds\":[" + a.blusaBranca() + "]}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("PECA_NAO_ENCONTRADA"));
    }
}
