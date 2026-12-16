package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Dados da conta (nome, senha, foto de perfil) e exclusao de verdade de catalogos e ocasioes. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = "vestiarium.storage.supabase-url=")
class ContaEExclusaoIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4, 5, 6};

    private String email;

    private String registrar() throws Exception {
        email = UUID.randomUUID() + "@teste.com";
        String corpo = mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fernanda\",\"email\":\"" + email + "\",\"senha\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.token");
    }

    private ResultActions consultar(String token, String caminho) throws Exception {
        return mvc.perform(get(caminho).header("Authorization", "Bearer " + token));
    }

    private ResultActions enviar(String metodo, String token, String caminho, String json) throws Exception {
        var req = metodo.equals("POST") ? post(caminho) : put(caminho);
        return mvc.perform(req.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions apagar(String token, String caminho) throws Exception {
        return mvc.perform(delete(caminho).header("Authorization", "Bearer " + token));
    }

    private ResultActions enviarFoto(String token, byte[] bytes) throws Exception {
        return mvc.perform(multipart("/conta/foto")
                .file(new MockMultipartFile("arquivo", "eu.jpg", "image/jpeg", bytes))
                .header("Authorization", "Bearer " + token));
    }

    private long idPorNome(String token, String caminho, String nome) throws Exception {
        String corpo = consultar(token, caminho).andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(corpo, "$[?(@.nome=='" + nome + "')].id");
        return ids.get(0).longValue();
    }

    private long fotosNoBanco(String url) {
        String id = url.substring(url.indexOf("/fotos/") + 7);
        return jdbc.sql("SELECT count(*) FROM peca_foto WHERE id = :id::uuid").param("id", id)
                .query(Long.class).single();
    }

    // ---------- conta ----------

    @Test
    void contaMostraRenomeiaETrocaSenha() throws Exception {
        String token = registrar();
        consultar(token, "/conta").andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Fernanda")).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fotoUrl").doesNotExist());

        enviar("PUT", token, "/conta", "{\"nome\":\"  Fê  \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Fê"));
        enviar("PUT", token, "/conta", "{\"nome\":\" \"}").andExpect(status().isBadRequest());

        enviar("PUT", token, "/conta/senha", "{\"senhaAtual\":\"errada123\",\"novaSenha\":\"nova12345\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("SENHA_ATUAL_INCORRETA"));
        enviar("PUT", token, "/conta/senha", "{\"senhaAtual\":\"senha1234\",\"novaSenha\":\"curta\"}")
                .andExpect(status().isBadRequest());
        enviar("PUT", token, "/conta/senha", "{\"senhaAtual\":\"senha1234\",\"novaSenha\":\"nova12345\"}")
                .andExpect(status().isNoContent());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"senha1234\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"nova12345\"}")).andExpect(status().isOk());
    }

    @Test
    void contaExigeLogin() throws Exception {
        mvc.perform(get("/conta")).andExpect(status().isUnauthorized());
    }

    @Test
    void fotoDePerfilTrocaApagaAAntigaERemove() throws Exception {
        String token = registrar();
        String primeira = enviarFoto(token, JPEG).andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").isNotEmpty()).andReturn().getResponse().getContentAsString();
        String url1 = JsonPath.read(primeira, "$.fotoUrl");
        assertEquals(1, fotosNoBanco(url1));
        mvc.perform(get("/fotos/" + url1.substring(url1.indexOf("/fotos/") + 7))).andExpect(status().isOk());
        consultar(token, "/conta").andExpect(jsonPath("$.fotoUrl").value(url1));

        String segunda = enviarFoto(token, JPEG).andReturn().getResponse().getContentAsString();
        String url2 = JsonPath.read(segunda, "$.fotoUrl");
        assertFalse(url1.equals(url2));
        assertEquals(0, fotosNoBanco(url1), "a foto antiga deve sair do banco");

        mvc.perform(delete("/conta/foto").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fotoUrl").doesNotExist());
        assertEquals(0, fotosNoBanco(url2));
    }

    @Test
    void fotoDePerfilRecusaArquivoQueNaoEImagemEFotoGrande() throws Exception {
        String token = registrar();
        enviarFoto(token, "nao e imagem".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("FOTO_INVALIDA"));
        byte[] grande = new byte[1024 * 1024 + 1];
        grande[0] = (byte) 0xFF; grande[1] = (byte) 0xD8; grande[2] = (byte) 0xFF;
        enviarFoto(token, grande).andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.codigo").value("FOTO_GRANDE"));
    }

    // ---------- exclusao ----------

    @Test
    void apagaValorDeCatalogoSemUsoEBloqueiaOQueUmaPecaUsa() throws Exception {
        String token = registrar();
        String criada = enviar("POST", token, "/catalogos/estampas", "{\"nome\":\"Bolinhas\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long livre = ((Number) JsonPath.read(criada, "$.id")).longValue();
        apagar(token, "/catalogos/estampas/" + livre).andExpect(status().isNoContent());
        String todas = consultar(token, "/catalogos/estampas?incluirInativos=true").andReturn().getResponse().getContentAsString();
        assertTrue(JsonPath.<List<Object>>read(todas, "$[?(@.id==" + livre + ")]").isEmpty());
        apagar(token, "/catalogos/estampas/" + livre).andExpect(status().isNotFound());

        // categoria em uso por uma peca: bloqueia e a mensagem manda desativar
        long blusa = idPorNome(token, "/catalogos/categorias", "Blusa");
        enviar("POST", token, "/pecas", "{\"categoriaId\":" + blusa + "}").andExpect(status().isCreated());
        apagar(token, "/catalogos/categorias/" + blusa).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CATALOGO_EM_USO"))
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("Desative")));
        consultar(token, "/catalogos/categorias").andExpect(jsonPath("$[?(@.id==" + blusa + ")]").isNotEmpty());
    }

    @Test
    void apagarCorLevaOsGostosDelaEApagarCategoriaLimpaAsProibicoesDaOcasiao() throws Exception {
        String token = registrar();
        long vermelho = idPorNome(token, "/catalogos/cores", "Vermelho");
        long preto = idPorNome(token, "/catalogos/cores", "Preto");
        String antes = consultar(token, "/preferencias/cores").andReturn().getResponse().getContentAsString();
        assertFalse(JsonPath.<List<Object>>read(antes, "$.preferencias[?(@.corAId==" + vermelho + " || @.corBId==" + vermelho + ")]").isEmpty(),
                "o seed registra preto + vermelho como nao combina");
        apagar(token, "/catalogos/cores/" + vermelho).andExpect(status().isNoContent());
        String depois = consultar(token, "/preferencias/cores").andReturn().getResponse().getContentAsString();
        assertTrue(JsonPath.<List<Object>>read(depois, "$.preferencias[?(@.corAId==" + vermelho + " || @.corBId==" + vermelho + ")]").isEmpty());
        consultar(token, "/catalogos/cores").andExpect(jsonPath("$[?(@.id==" + preto + ")]").isNotEmpty());

        // categoria proibida numa ocasiao: apagar a categoria tira a proibicao em vez de falhar
        long camiseta = idPorNome(token, "/catalogos/categorias", "Camiseta");
        String ocasioes = consultar(token, "/ocasioes").andReturn().getResponse().getContentAsString();
        assertFalse(JsonPath.<List<Object>>read(ocasioes, "$[?(@.nome=='Escritório')].categoriasProibidasIds[?(@==" + camiseta + ")]").isEmpty());
        apagar(token, "/catalogos/categorias/" + camiseta).andExpect(status().isNoContent());
        String ocasioesDepois = consultar(token, "/ocasioes").andReturn().getResponse().getContentAsString();
        assertTrue(JsonPath.<List<Object>>read(ocasioesDepois, "$[?(@.nome=='Escritório')].categoriasProibidasIds[?(@==" + camiseta + ")]").isEmpty());
    }

    @Test
    void naoApagaCatalogoDeOutraUsuaria() throws Exception {
        String dona = registrar();
        long estampa = idPorNome(dona, "/catalogos/estampas", "Floral");
        String outra = registrar();
        apagar(outra, "/catalogos/estampas/" + estampa).andExpect(status().isNotFound());
        consultar(dona, "/catalogos/estampas").andExpect(jsonPath("$[?(@.id==" + estampa + ")]").isNotEmpty());
        apagar(outra, "/catalogos/desconhecido/1").andExpect(status().isNotFound());
    }

    @Test
    void apagaOcasiaoSemUsoEBloqueiaAQueEstaEmLookOuAgenda() throws Exception {
        String token = registrar();
        String criada = enviar("POST", token, "/ocasioes", "{\"nome\":\"Formatura\",\"formalidadeMinima\":5,"
                + "\"exigeCalcadoFechado\":true,\"categoriasProibidasIds\":[]}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long formatura = ((Number) JsonPath.read(criada, "$.id")).longValue();
        apagar(token, "/ocasioes/" + formatura).andExpect(status().isNoContent());
        apagar(token, "/ocasioes/" + formatura).andExpect(status().isNotFound());

        long casa = idPorNome(token, "/ocasioes", "Casa");
        long usuario = jdbc.sql("SELECT id FROM usuario WHERE email = :e").param("e", email).query(Long.class).single();
        long look = jdbc.sql("INSERT INTO look (usuario_id, nome) VALUES (:u, 'Teste') RETURNING id")
                .param("u", usuario).query(Long.class).single();
        jdbc.sql("INSERT INTO look_ocasiao (look_id, ocasiao_id) VALUES (:l, :o)").param("l", look).param("o", casa).update();
        apagar(token, "/ocasioes/" + casa).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("OCASIAO_EM_USO"))
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("Desative")));

        // apagando o look, a ocasiao fica livre
        jdbc.sql("DELETE FROM look WHERE id = :l").param("l", look).update();
        apagar(token, "/ocasioes/" + casa).andExpect(status().isNoContent());
        assertNull(jdbc.sql("SELECT id FROM ocasiao WHERE id = :o").param("o", casa).query(Long.class).optional().orElse(null));
    }
}
