package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.gustavothemyus.vestiarium.shared.Datas;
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

/** Fase 2: looks, uso, agenda, vereditos, estatisticas e exclusao de peca em look (RN-01..08, RN-26). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class LookAgendaIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    // ---------- helpers ----------

    private String registrar() throws Exception {
        String email = UUID.randomUUID() + "@teste.com";
        String corpo = mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fernanda\",\"email\":\"" + email + "\",\"senha\":\"senha1234\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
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

    private ResultActions apagar(String token, String url) throws Exception {
        return mvc.perform(delete(url).header("Authorization", "Bearer " + token));
    }

    private long id(String corpo) {
        return ((Number) JsonPath.read(corpo, "$.id")).longValue();
    }

    private long idDe(String token, String rota, String nome) throws Exception {
        String corpo = consultar(token, "/catalogos/" + rota).andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(corpo, "$[?(@.nome=='" + nome + "')].id");
        return ids.get(0).longValue();
    }

    private long peca(String token, String categoria) throws Exception {
        String corpo = enviar("POST", token, "/pecas", "{\"categoriaId\":" + idDe(token, "categorias", categoria) + "}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return id(corpo);
    }

    private String json(String nome, List<Long> ocasioes, long... pecas) {
        var ids = new StringBuilder();
        for (long p : pecas) {
            ids.append(ids.length() > 0 ? "," : "").append(p);
        }
        return "{\"nome\":" + (nome == null ? "null" : "\"" + nome + "\"") + ",\"ocasiaoIds\":" + ocasioes
                + ",\"pecaIds\":[" + ids + "]}";
    }

    private long ocasiao(String token, String nome) throws Exception {
        String corpo = consultar(token, "/ocasioes").andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(corpo, "$[?(@.nome=='" + nome + "')].id");
        return ids.get(0).longValue();
    }

    /** Look completo: blusa, calca, tenis, bolsa e cinto. Devolve os ids na mesma ordem. */
    private long[] pecasDoLook(String token) throws Exception {
        return new long[]{peca(token, "Blusa"), peca(token, "Calça"), peca(token, "Tênis"), peca(token, "Bolsa"),
                peca(token, "Cinto")};
    }

    // ---------- look ----------

    @Test
    void montaLookComBolsaEAcessorioSeparadosEColagemNaOrdemCerta() throws Exception {
        String token = registrar();
        long[] p = pecasDoLook(token);
        long escritorio = ocasiao(token, "Escritório");

        // ordem de envio embaralhada de proposito: a colagem sai topo, base, calcado, bolsa, acessorio
        String corpo = enviar("POST", token, "/looks",
                json("Segunda", List.of(escritorio), p[4], p[3], p[2], p[1], p[0]))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Segunda"))
                .andExpect(jsonPath("$.incompleto").value(false))
                .andExpect(jsonPath("$.favorito").value(false))
                .andExpect(jsonPath("$.ocasiaoIds[0]").value((int) escritorio))
                .andExpect(jsonPath("$.itens.length()").value(5))
                .andExpect(jsonPath("$.itens[0].slot").value("TOPO"))
                .andExpect(jsonPath("$.itens[1].slot").value("BASE"))
                .andExpect(jsonPath("$.itens[2].slot").value("CALCADO"))
                .andExpect(jsonPath("$.itens[3].slot").value("BOLSA"))
                .andExpect(jsonPath("$.itens[4].slot").value("ACESSORIO"))
                .andReturn().getResponse().getContentAsString();

        consultar(token, "/looks/" + id(corpo)).andExpect(status().isOk());
        consultar(token, "/looks").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void lookInvalidoEBarradoComCodigoDaRegra() throws Exception {
        String token = registrar();
        long blusa = peca(token, "Blusa");
        long calca = peca(token, "Calça");
        long tenis = peca(token, "Tênis");
        long vestido = peca(token, "Vestido");

        enviar("POST", token, "/looks", json(null, List.of(), blusa, calca))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("LOOK_INCOMPLETO"));
        enviar("POST", token, "/looks", json(null, List.of(), vestido, blusa, tenis))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LOOK_PECA_UNICA_BLOQUEIA"));
        enviar("POST", token, "/looks", json(null, List.of(), blusa, blusa, calca, tenis))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("LOOK_PECA_REPETIDA"));
        enviar("POST", token, "/looks", json(null, List.of(), vestido, tenis)).andExpect(status().isCreated());
        enviar("POST", token, "/looks", json(null, List.of(9999999L), vestido, tenis))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("OCASIAO_INVALIDA"));
    }

    @Test
    void usarLookMarcaTodasAsPecasEContaUsoLiberarDesfaz() throws Exception {
        String token = registrar();
        long[] p = pecasDoLook(token);
        long look = id(enviar("POST", token, "/looks", json(null, List.of(), p[0], p[1], p[2], p[3], p[4]))
                .andReturn().getResponse().getContentAsString());

        enviar("POST", token, "/looks/" + look + "/usar", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[?(@.disponivel==true)]").isEmpty());
        for (long pecaId : p) {
            consultar(token, "/pecas/" + pecaId).andExpect(jsonPath("$.disponivel").value(false))
                    .andExpect(jsonPath("$.vezesUsada").value(1))
                    .andExpect(jsonPath("$.ultimoUso").value(Datas.hoje().toString()));
        }

        // usar de novo nao conta dobrado: so a transicao disponivel para usada conta (RN-06)
        enviar("POST", token, "/looks/" + look + "/usar", "").andExpect(status().isOk());
        consultar(token, "/pecas/" + p[0]).andExpect(jsonPath("$.vezesUsada").value(1));

        enviar("POST", token, "/looks/" + look + "/liberar", "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens[?(@.disponivel==false)]").isEmpty());
        consultar(token, "/pecas/" + p[0]).andExpect(jsonPath("$.vezesUsada").value(1));
    }

    @Test
    void editarFavoritarEExcluirLook() throws Exception {
        String token = registrar();
        long[] p = pecasDoLook(token);
        long look = id(enviar("POST", token, "/looks", json("A", List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        enviar("PUT", token, "/looks/" + look, json("B", List.of(), p[0], p[1], p[2], p[3]))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("B"))
                .andExpect(jsonPath("$.itens.length()").value(4));
        enviar("PATCH", token, "/looks/" + look + "/favorito", "{\"favorito\":true}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.favorito").value(true));
        consultar(token, "/looks?favoritos=true").andExpect(jsonPath("$.length()").value(1));
        apagar(token, "/looks/" + look).andExpect(status().isNoContent());
        consultar(token, "/looks/" + look).andExpect(status().isNotFound());
        consultar(token, "/pecas/" + p[0]).andExpect(status().isOk());
    }

    // ---------- exclusao de peca (RF-08, RN-26) ----------

    @Test
    void excluirPecaEmLookPedeConfirmacaoEDeixaOLookIncompleto() throws Exception {
        String token = registrar();
        long[] p = pecasDoLook(token);
        long look = id(enviar("POST", token, "/looks", json("Faculdade", List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        apagar(token, "/pecas/" + p[0]).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PECA_EM_LOOKS"));
        consultar(token, "/pecas/" + p[0]).andExpect(status().isOk());

        apagar(token, "/pecas/" + p[0] + "?confirmar=true").andExpect(status().isNoContent());
        consultar(token, "/looks/" + look).andExpect(status().isOk())
                .andExpect(jsonPath("$.incompleto").value(true))
                .andExpect(jsonPath("$.itens.length()").value(2));
        enviar("POST", token, "/looks/" + look + "/usar", "")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("LOOK_INCOMPLETO"));

        // consertar o look com uma blusa nova tira o aviso
        long nova = peca(token, "Camisa");
        enviar("PUT", token, "/looks/" + look, json("Faculdade", List.of(), nova, p[1], p[2]))
                .andExpect(status().isOk()).andExpect(jsonPath("$.incompleto").value(false));
    }

    @Test
    void excluirPecaForaDeLookContinuaSemConfirmacao() throws Exception {
        String token = registrar();
        long solta = peca(token, "Blusa");
        apagar(token, "/pecas/" + solta).andExpect(status().isNoContent());
    }

    // ---------- agenda ----------

    @Test
    void agendaMostraTrintaDiasENaoReservaPecaHoje() throws Exception {
        String token = registrar();
        long[] p = pecasDoLook(token);
        long escritorio = ocasiao(token, "Escritório");
        long look = id(enviar("POST", token, "/looks", json("Reunião", List.of(escritorio), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());
        var amanha = Datas.hoje().plusDays(1);

        enviar("PUT", token, "/agenda/" + amanha, "{\"lookId\":" + look + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(amanha.toString()))
                .andExpect(jsonPath("$.ocasiaoIds[0]").value((int) escritorio)); // herda do look

        consultar(token, "/agenda")
                .andExpect(jsonPath("$.length()").value(30))
                .andExpect(jsonPath("$[29].data").value(Datas.hoje().plusDays(29).toString()))
                .andExpect(jsonPath("$[0].data").value(Datas.hoje().toString()))
                .andExpect(jsonPath("$[0].look").doesNotExist())
                .andExpect(jsonPath("$[1].look.id").value((int) look))
                .andExpect(jsonPath("$[1].look.itens.length()").value(3));

        // RN-08: agendar nao deixa nada indisponivel hoje
        consultar(token, "/pecas/" + p[0]).andExpect(jsonPath("$.disponivel").value(true));

        // reagendar o mesmo dia troca o look, nao duplica
        long outro = id(enviar("POST", token, "/looks", json("Outro", List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());
        enviar("PUT", token, "/agenda/" + amanha, "{\"lookId\":" + outro + ",\"ocasiaoIds\":[]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.ocasiaoIds.length()").value(0));
        consultar(token, "/agenda").andExpect(jsonPath("$[1].look.id").value((int) outro));

        apagar(token, "/agenda/" + amanha).andExpect(status().isNoContent());
        consultar(token, "/agenda").andExpect(jsonPath("$[1].look").doesNotExist());

        // o ultimo dia da janela (hoje + 29) aceita; o seguinte nao
        enviar("PUT", token, "/agenda/" + Datas.hoje().plusDays(29), "{\"lookId\":" + look + "}").andExpect(status().isOk());
        consultar(token, "/agenda").andExpect(jsonPath("$[29].look.id").value((int) look));
        enviar("PUT", token, "/agenda/" + Datas.hoje().plusDays(30), "{\"lookId\":" + look + "}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("DATA_LONGE"));
    }

    @Test
    void agendaRecusaDataPassadaELookIncompleto() throws Exception {
        String token = registrar();
        long[] p = pecasDoLook(token);
        long look = id(enviar("POST", token, "/looks", json(null, List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        enviar("PUT", token, "/agenda/" + Datas.hoje().minusDays(1), "{\"lookId\":" + look + "}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("DATA_PASSADA"));

        apagar(token, "/pecas/" + p[1] + "?confirmar=true").andExpect(status().isNoContent());
        enviar("PUT", token, "/agenda/" + Datas.hoje(), "{\"lookId\":" + look + "}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("LOOK_INCOMPLETO"));
    }

    // ---------- veredito (RF-21) ----------

    @Test
    void vereditoDoParIndependeDaOrdemETrocaAoRegistrarDeNovo() throws Exception {
        String token = registrar();
        long a = peca(token, "Blusa");
        long b = peca(token, "Calça");

        enviar("POST", token, "/vereditos", "{\"pecaAId\":" + b + ",\"pecaBId\":" + a + ",\"veredito\":\"NAO_COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.veredito").value("NAO_COMBINA"))
                .andExpect(jsonPath("$.pecaA.id").value((int) a)); // gravado com o menor id primeiro
        enviar("POST", token, "/vereditos", "{\"pecaAId\":" + a + ",\"pecaBId\":" + b + ",\"veredito\":\"COMBINA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.veredito").value("COMBINA"));

        String lista = consultar(token, "/vereditos?pecaId=" + a).andExpect(jsonPath("$.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        consultar(token, "/vereditos?pecaId=999999").andExpect(jsonPath("$.length()").value(0));

        enviar("POST", token, "/vereditos", "{\"pecaAId\":" + a + ",\"pecaBId\":" + a + ",\"veredito\":\"COMBINA\"}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("VEREDITO_MESMA_PECA"));
        enviar("POST", token, "/vereditos", "{\"pecaAId\":" + a + ",\"pecaBId\":999999,\"veredito\":\"COMBINA\"}")
                .andExpect(status().isNotFound());

        apagar(token, "/vereditos/" + ((Number) JsonPath.read(lista, "$[0].id")).longValue())
                .andExpect(status().isNoContent());
        consultar(token, "/vereditos").andExpect(jsonPath("$.length()").value(0));
    }

    // ---------- estatistica (RF-28) ----------

    @Test
    void estatisticaMostraUsosUltimoUsoENuncaUsadas() throws Exception {
        String token = registrar();
        long usada = peca(token, "Blusa");
        long parada = peca(token, "Calça");

        enviar("PATCH", token, "/pecas/" + usada + "/disponibilidade", "{\"disponivel\":false}").andExpect(status().isOk());
        enviar("PATCH", token, "/pecas/" + usada + "/disponibilidade", "{\"disponivel\":true}").andExpect(status().isOk());
        enviar("PATCH", token, "/pecas/" + usada + "/disponibilidade", "{\"disponivel\":false}").andExpect(status().isOk());

        consultar(token, "/estatisticas")
                .andExpect(jsonPath("$.totalPecas").value(2))
                .andExpect(jsonPath("$.nuncaUsadas").value(1))
                .andExpect(jsonPath("$.totalUsos").value(2))
                .andExpect(jsonPath("$.itens[0].id").value((int) usada))
                .andExpect(jsonPath("$.itens[0].vezesUsada").value(2))
                .andExpect(jsonPath("$.itens[0].ultimoUso").value(Datas.hoje().toString()))
                .andExpect(jsonPath("$.itens[1].id").value((int) parada))
                .andExpect(jsonPath("$.itens[1].nuncaUsada").value(true));
        consultar(token, "/estatisticas?nuncaUsadas=true")
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.totalPecas").value(2));
    }

    // ---------- isolamento (RNF-06) ----------

    @Test
    void outraContaNaoVeNemUsaLooksPecasEAgendaAlheios() throws Exception {
        String dona = registrar();
        String outra = registrar();
        long[] p = pecasDoLook(dona);
        long look = id(enviar("POST", dona, "/looks", json(null, List.of(), p[0], p[1], p[2]))
                .andReturn().getResponse().getContentAsString());

        consultar(outra, "/looks").andExpect(jsonPath("$.length()").value(0));
        consultar(outra, "/looks/" + look).andExpect(status().isNotFound());
        enviar("POST", outra, "/looks/" + look + "/usar", "").andExpect(status().isNotFound());
        enviar("PATCH", outra, "/looks/" + look + "/favorito", "{\"favorito\":true}").andExpect(status().isNotFound());
        apagar(outra, "/looks/" + look).andExpect(status().isNotFound());
        enviar("PUT", outra, "/agenda/" + Datas.hoje(), "{\"lookId\":" + look + "}").andExpect(status().isNotFound());
        enviar("POST", outra, "/looks", json(null, List.of(), p[0], p[1], p[2])).andExpect(status().isNotFound());
        enviar("POST", outra, "/vereditos",
                "{\"pecaAId\":" + p[0] + ",\"pecaBId\":" + p[1] + ",\"veredito\":\"COMBINA\"}").andExpect(status().isNotFound());
        consultar(outra, "/estatisticas").andExpect(jsonPath("$.totalPecas").value(0));
        // nada disso mexeu na peca da dona
        consultar(dona, "/pecas/" + p[0]).andExpect(jsonPath("$.disponivel").value(true));
        assertEquals(3, ((List<?>) JsonPath.read(
                consultar(dona, "/looks/" + look).andReturn().getResponse().getContentAsString(), "$.itens")).size());
    }
}
