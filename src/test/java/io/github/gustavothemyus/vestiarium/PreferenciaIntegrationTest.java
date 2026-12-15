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

/** Fase 4: preferências de cor (RF-32, RF-34) e aprendizado por contagem (RN-21, RN-22, RN-23). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PreferenciaIntegrationTest {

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

    private long peca(String token, String categoria, String cor) throws Exception {
        String corpo = enviar(token, "/pecas", "{\"categoriaId\":" + idDe(token, "categorias", categoria)
                + ",\"corPrimariaId\":" + idDe(token, "cores", cor) + ",\"formalidade\":3,\"faixaTermica\":2,"
                + "\"nome\":\"" + categoria + " " + cor + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(corpo, "$.id")).longValue();
    }

    /** Look de três peças; devolve o id do look e dos pecas. */
    private long[] look(String token, String corTopo, String corBase, String corCalcado) throws Exception {
        long t = peca(token, "Blusa", corTopo);
        long b = peca(token, "Calça", corBase);
        long c = peca(token, "Tênis", corCalcado);
        String corpo = enviar(token, "/looks", "{\"pecaIds\":[" + t + "," + b + "," + c + "],\"ocasiaoIds\":[]}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new long[]{((Number) JsonPath.read(corpo, "$.id")).longValue(), t, b, c};
    }

    private void usar(String token, long look) throws Exception {
        enviar(token, "/looks/" + look + "/usar", "").andExpect(status().isOk());
    }

    private void liberar(String token, long look) throws Exception {
        enviar(token, "/looks/" + look + "/liberar", "").andExpect(status().isOk());
    }

    private String preferencias(String token) throws Exception {
        return consultar(token, "/preferencias/cores").andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private int quantas(String corpo, String filtro) {
        return ((List<?>) JsonPath.read(corpo, filtro)).size();
    }

    // ---------- testes ----------

    @Test
    void contaNovaJaMostraOsTresParesMarcadosPorElaComOrigemManual() throws Exception {
        String corpo = preferencias(registrar());

        assertEquals(3, quantas(corpo, "$.preferencias[?(@.origem=='MANUAL')]"));
        assertEquals(0, quantas(corpo, "$.preferencias[?(@.origem=='APRENDIDA')]"));
        assertEquals(1, quantas(corpo, "$.preferencias[?(@.veredito=='NAO_COMBINA')]"));
        assertEquals(0, quantas(corpo, "$.emObservacao"));
    }

    @Test
    void depoisDeTresUsosOsParesDoLookViramPreferenciaAprendidaVisivelEApagavel() throws Exception {
        String token = registrar();
        long[] l = look(token, "Rosa", "Verde", "Branco"); // nenhum par destes está no seed

        usar(token, l[0]);
        String uma = preferencias(token);
        assertEquals(0, quantas(uma, "$.preferencias[?(@.origem=='APRENDIDA')]"));
        assertEquals(3, quantas(uma, "$.emObservacao[?(@.peso==1)]"), "RN-23: o que está em observação aparece");

        liberar(token, l[0]);
        usar(token, l[0]);
        liberar(token, l[0]);
        usar(token, l[0]);
        String tres = preferencias(token);
        assertEquals(3, quantas(tres, "$.preferencias[?(@.origem=='APRENDIDA' && @.veredito=='COMBINA' && @.peso==3)]"));
        assertEquals(0, quantas(tres, "$.emObservacao"), "virou preferência: sai da observação");

        // apagar uma aprendida zera a contagem: ela não volta sozinha no uso seguinte
        List<Number> aprendidas = JsonPath.read(tres, "$.preferencias[?(@.origem=='APRENDIDA')].id");
        long apagada = aprendidas.get(0).longValue();
        mvc.perform(delete("/preferencias/cores/" + apagada).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        liberar(token, l[0]);
        usar(token, l[0]);
        String depois = preferencias(token);
        assertEquals(2, quantas(depois, "$.preferencias[?(@.origem=='APRENDIDA')]"));
        assertEquals(1, quantas(depois, "$.emObservacao[?(@.peso==1)]"), "recomeça do 1, não volta com peso 4");
    }

    @Test
    void preferenciaMarcadaPorElaNuncaEhAlteradaPeloAprendizado() throws Exception {
        String token = registrar();
        long[] l = look(token, "Branco", "Azul", "Preto"); // branco com azul já é COMBINA manual no seed

        usar(token, l[0]);
        liberar(token, l[0]);
        usar(token, l[0]);
        liberar(token, l[0]);
        usar(token, l[0]);
        String corpo = preferencias(token);

        assertEquals(3, quantas(corpo, "$.preferencias[?(@.origem=='MANUAL')]"));
        assertEquals(0, quantas(corpo, "$.preferencias[?(@.origem=='MANUAL' && @.peso!=0)]"));
        assertEquals(2, quantas(corpo, "$.preferencias[?(@.origem=='APRENDIDA')]"),
                "só os outros dois pares (branco-preto e azul-preto) aprenderam");
    }

    @Test
    void elaMarcaTrocaEApagaPreferenciaDeCor() throws Exception {
        String token = registrar();
        long rosa = idDe(token, "cores", "Rosa");
        long verde = idDe(token, "cores", "Verde");

        String criada = enviar(token, "/preferencias/cores",
                "{\"corAId\":" + rosa + ",\"corBId\":" + verde + ",\"veredito\":\"NAO_COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.origem").value("MANUAL")).andReturn()
                .getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(criada, "$.id")).longValue();

        // mesma dupla na ordem inversa troca o veredito em vez de duplicar
        enviar(token, "/preferencias/cores",
                "{\"corAId\":" + verde + ",\"corBId\":" + rosa + ",\"veredito\":\"COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.veredito").value("COMBINA"));
        assertEquals(4, quantas(preferencias(token), "$.preferencias"));

        enviar(token, "/preferencias/cores",
                "{\"corAId\":" + rosa + ",\"corBId\":" + rosa + ",\"veredito\":\"COMBINA\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("PREFERENCIA_MESMA_COR"));

        mvc.perform(delete("/preferencias/cores/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        assertEquals(3, quantas(preferencias(token), "$.preferencias"));
    }

    @Test
    void preferenciaDeOutraContaNaoExisteParaQuemPergunta() throws Exception {
        String dona = registrar();
        String outra = registrar();
        long idDaDona = ((Number) JsonPath.read(preferencias(dona), "$.preferencias[0].id")).longValue();

        mvc.perform(delete("/preferencias/cores/" + idDaDona).header("Authorization", "Bearer " + outra))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("PREFERENCIA_NAO_ENCONTRADA"));
        enviar(outra, "/preferencias/cores", "{\"corAId\":" + idDe(dona, "cores", "Rosa") + ",\"corBId\":"
                + idDe(dona, "cores", "Verde") + ",\"veredito\":\"COMBINA\"}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("COR_NAO_ENCONTRADA"));
        mvc.perform(get("/preferencias/cores")).andExpect(status().isUnauthorized());
    }

    @Test
    void recusarUmLookSugeridoTiraPesoEPassaADescontarPontoSemNuncaEliminar() throws Exception {
        String token = registrar();
        long[] l = look(token, "Rosa", "Verde", "Branco");
        long casa = ((Number) JsonPath.<List<Number>>read(consultar(token, "/ocasioes").andReturn().getResponse()
                .getContentAsString(), "$[?(@.nome=='Casa')].id").get(0)).longValue();
        String recusa = "{\"pecaIds\":[" + l[1] + "," + l[2] + "," + l[3] + "]}";

        enviar(token, "/sugestoes/recusar", recusa).andExpect(status().isNoContent());
        enviar(token, "/sugestoes/recusar", recusa).andExpect(status().isNoContent());

        String corpo = preferencias(token);
        assertEquals(3, quantas(corpo, "$.emObservacao[?(@.peso==-2)]"));
        assertEquals(0, quantas(corpo, "$.preferencias[?(@.origem=='APRENDIDA')]"), "recusa nunca cria preferência");

        String sugestao = enviar(token, "/sugestoes", "{\"ocasiaoIds\":[" + casa + "]}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(1, quantas(sugestao, "$.looks"), "continua sendo sugerido: só perde pontos");
        List<String> motivos = JsonPath.read(sugestao, "$.looks[0].motivos[*]");
        assertTrue(motivos.stream().anyMatch(m -> m.contains("recusou essa combinação 2 vezes") && m.contains("(-1)")),
                motivos.toString());
    }

    @Test
    void recusaValidaEntradaEIgnoraPecaDeOutraConta() throws Exception {
        String dona = registrar();
        String outra = registrar();
        long[] l = look(dona, "Rosa", "Verde", "Branco");

        enviar(dona, "/sugestoes/recusar", "{\"pecaIds\":[]}").andExpect(status().isBadRequest());
        enviar(outra, "/sugestoes/recusar", "{\"pecaIds\":[" + l[1] + "," + l[2] + "," + l[3] + "]}")
                .andExpect(status().isNoContent());

        assertEquals(0, quantas(preferencias(dona), "$.emObservacao"), "peça de outra conta não conta (RNF-06)");
        assertEquals(0, quantas(preferencias(outra), "$.emObservacao"));
    }
}
