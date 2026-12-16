package io.github.gustavothemyus.vestiarium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import io.github.gustavothemyus.vestiarium.usuario.GoogleTokenVerifier;
import io.github.gustavothemyus.vestiarium.usuario.GoogleTokenVerifier.Identidade;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Login com Google com o verificador do token trocado por um falso (a conferencia real tem teste proprio). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = "vestiarium.google.client-id=cliente-de-teste")
class LoginGoogleIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @MockitoBean
    GoogleTokenVerifier google;

    private ResultActions entrar(String credential) throws Exception {
        return mvc.perform(post("/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"" + credential + "\"}"));
    }

    private void googleDiz(String sub, String email, boolean verificado, String nome) {
        when(google.ativo()).thenReturn(true);
        doReturn(new Identidade(sub, email, verificado, nome)).when(google).verificar(any());
    }

    private String token(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.token");
    }

    private long usuarios(String email) {
        return jdbc.sql("SELECT count(*) FROM usuario WHERE email = :e").param("e", email).query(Long.class).single();
    }

    @Test
    void configMostraOClientIdQuandoOLoginEstaAtivo() throws Exception {
        when(google.ativo()).thenReturn(true);
        when(google.clientId()).thenReturn("cliente-de-teste");
        mvc.perform(get("/auth/google/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.clientId").value("cliente-de-teste"));
    }

    @Test
    void contaNovaNasceComOSeedESemSenhaEDepoisDefineUma() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        googleDiz("sub-" + UUID.randomUUID(), email, true, "Fernanda Google");
        String t1 = token(entrar("tok").andExpect(status().isOk()));

        mvc.perform(get("/conta").header("Authorization", "Bearer " + t1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Fernanda Google")).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.temSenha").value(false)).andExpect(jsonPath("$.google").value(true));
        // o seed de catalogos roda como no cadastro normal
        mvc.perform(get("/catalogos/categorias").header("Authorization", "Bearer " + t1))
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThan(5)));

        // a senha sorteada ninguem conhece: entrar por e-mail e senha so depois de definir uma
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"qualquer-coisa\"}")).andExpect(status().isUnauthorized());
        mvc.perform(put("/conta/senha").header("Authorization", "Bearer " + t1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"novaSenha\":\"minha-senha-1\"}")).andExpect(status().isNoContent());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"minha-senha-1\"}")).andExpect(status().isOk());
        mvc.perform(get("/conta").header("Authorization", "Bearer " + t1)).andExpect(jsonPath("$.temSenha").value(true));
        // agora que ha senha, trocar exige a atual
        mvc.perform(put("/conta/senha").header("Authorization", "Bearer " + t1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"novaSenha\":\"outra-senha-22\"}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SENHA_ATUAL_INCORRETA"));
    }

    @Test
    void entrarDeNovoReaproveitaAContaSemDuplicar() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        googleDiz("sub-" + UUID.randomUUID(), email, true, "Ana");
        entrar("a").andExpect(status().isOk());
        entrar("b").andExpect(status().isOk());
        assertEquals(1, usuarios(email));
    }

    @Test
    void emailJaCadastradoComSenhaViraLigacaoENaoCriaOutraConta() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        String corpo = mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Bia\",\"email\":\"" + email + "\",\"senha\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        String tokenAntigo = JsonPath.read(corpo, "$.token");
        mvc.perform(post("/pecas").header("Authorization", "Bearer " + tokenAntigo).contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoriaId\":" + primeiraCategoria(tokenAntigo) + "}")).andExpect(status().isCreated());

        googleDiz("sub-" + UUID.randomUUID(), email, true, "Bia do Google");
        String t = token(entrar("x").andExpect(status().isOk()));
        assertEquals(1, usuarios(email));
        // e a mesma conta: mantem a peca, o nome e a senha antiga
        mvc.perform(get("/pecas").header("Authorization", "Bearer " + t)).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/conta").header("Authorization", "Bearer " + t)).andExpect(jsonPath("$.nome").value("Bia"))
                .andExpect(jsonPath("$.temSenha").value(true)).andExpect(jsonPath("$.google").value(true));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"senha1234\"}")).andExpect(status().isOk());
    }

    private long primeiraCategoria(String token) throws Exception {
        String c = mvc.perform(get("/catalogos/categorias").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(c, "$[0].id")).longValue();
    }

    @Test
    void recusaEmailNaoVerificadoETokenInvalidoEOutraContaGoogleNoMesmoEmail() throws Exception {
        String email = UUID.randomUUID() + "@gmail.test";
        googleDiz("sub-" + UUID.randomUUID(), email, false, "Carla");
        entrar("x").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("GOOGLE_EMAIL_NAO_VERIFICADO"));
        assertEquals(0, usuarios(email));

        when(google.verificar(any())).thenThrow(new NegocioException(HttpStatus.UNAUTHORIZED, "GOOGLE_TOKEN_INVALIDO", "ruim", null));
        entrar("falso").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("GOOGLE_TOKEN_INVALIDO"));
        mvc.perform(post("/auth/google").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());

        googleDiz("sub-primeiro", email, true, "Carla");
        entrar("a").andExpect(status().isOk());
        googleDiz("sub-segundo", email, true, "Carla");
        entrar("b").andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("GOOGLE_CONTA_DIFERENTE"));
    }
}
