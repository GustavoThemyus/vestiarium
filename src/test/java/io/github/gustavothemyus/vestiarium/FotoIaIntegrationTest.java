package io.github.gustavothemyus.vestiarium;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.gustavothemyus.vestiarium.ia.GeminiFoto;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Melhoria de foto com IA: exige login, valida o tipo, limita por hora e devolve a imagem (Gemini trocado por um falso). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class FotoIaIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    GeminiFoto gemini;

    private String novoToken() throws Exception {
        String corpo = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ia\",\"email\":\"" + UUID.randomUUID() + "@ia.test\",\"senha\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.token");
    }

    private static MockMultipartFile foto(String tipo) {
        return new MockMultipartFile("arquivo", "p.jpg", tipo, new byte[] {1, 2, 3});
    }

    @Test
    void configExigeLoginEDizSeEstaAtivo() throws Exception {
        mvc.perform(get("/ia/foto/config")).andExpect(status().isUnauthorized());
        when(gemini.ativo()).thenReturn(true);
        mvc.perform(get("/ia/foto/config").header("Authorization", "Bearer " + novoToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    void melhoraDevolvendoABase64EValidaOTipo() throws Exception {
        String t = novoToken();
        when(gemini.ativo()).thenReturn(true);
        doReturn(new GeminiFoto.Imagem(new byte[] {7, 7}, "image/png")).when(gemini).melhorar(any(), eq("image/jpeg"));
        mvc.perform(multipart("/ia/foto/melhorar").file(foto("image/jpeg")).header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imagem").value("Bwc=")).andExpect(jsonPath("$.tipo").value("image/png"));
        mvc.perform(multipart("/ia/foto/melhorar").file(foto("application/pdf")).header("Authorization", "Bearer " + t))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.codigo").value("FOTO_TIPO_INVALIDO"));
        mvc.perform(multipart("/ia/foto/melhorar").file(foto("image/jpeg"))).andExpect(status().isUnauthorized());
    }

    @Test
    void limitaVinteMelhoriasPorHoraPorPessoa() throws Exception {
        String t = novoToken();
        when(gemini.ativo()).thenReturn(true);
        doReturn(new GeminiFoto.Imagem(new byte[] {1}, "image/png")).when(gemini).melhorar(any(), any());
        for (int i = 0; i < 20; i++) {
            mvc.perform(multipart("/ia/foto/melhorar").file(foto("image/jpeg")).header("Authorization", "Bearer " + t)).andExpect(status().isOk());
        }
        mvc.perform(multipart("/ia/foto/melhorar").file(foto("image/jpeg")).header("Authorization", "Bearer " + t))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.codigo").value("IA_LIMITE_HORA"));
        // outra pessoa não é afetada
        mvc.perform(multipart("/ia/foto/melhorar").file(foto("image/jpeg")).header("Authorization", "Bearer " + novoToken())).andExpect(status().isOk());
    }

    @Test
    void desligadoRecusa() throws Exception {
        when(gemini.ativo()).thenReturn(false);
        mvc.perform(multipart("/ia/foto/melhorar").file(foto("image/jpeg")).header("Authorization", "Bearer " + novoToken()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("IA_INDISPONIVEL"));
    }
}
