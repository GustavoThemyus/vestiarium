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
import io.github.gustavothemyus.vestiarium.ai.CloudflarePhoto;
import io.github.gustavothemyus.vestiarium.ai.PhotoPrompt;
import io.github.gustavothemyus.vestiarium.piece.Slot;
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

/**
 * AI photo improvement: requires login, validates the type, limits per hour and returns the image (Cloudflare
 * replaced by a fake).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AiPhotoIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    CloudflarePhoto cloudflare;

    private String newToken() throws Exception {
        String body = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ia\",\"email\":\"" + UUID.randomUUID() + "@ia.test\",\"password\":\"senha1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private static MockMultipartFile photo(String type) {
        return new MockMultipartFile("file", "p.jpg", type, new byte[] {1, 2, 3});
    }

    @Test
    void configRequiresLoginAndSaysIfActive() throws Exception {
        mvc.perform(get("/ai/photo/config")).andExpect(status().isUnauthorized());
        when(cloudflare.active()).thenReturn(true);
        mvc.perform(get("/ai/photo/config").header("Authorization", "Bearer " + newToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void improvesReturningBase64AndValidatesType() throws Exception {
        String t = newToken();
        when(cloudflare.active()).thenReturn(true);
        doReturn(new CloudflarePhoto.Image(new byte[] {7, 7}, "image/png")).when(cloudflare).improve(any(), eq("image/jpeg"), eq(PhotoPrompt.of(Slot.CALCADO)));
        mvc.perform(multipart("/ai/photo/improve").file(photo("image/jpeg")).param("slot", "CALCADO").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.image").value("Bwc=")).andExpect(jsonPath("$.type").value("image/png"));
        mvc.perform(multipart("/ai/photo/improve").file(photo("application/pdf")).header("Authorization", "Bearer " + t))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.code").value("PHOTO_TYPE_INVALID"));
        mvc.perform(multipart("/ai/photo/improve").file(photo("image/jpeg"))).andExpect(status().isUnauthorized());
    }

    @Test
    void limitsTwentyImprovementsPerHourPerPerson() throws Exception {
        String t = newToken();
        when(cloudflare.active()).thenReturn(true);
        doReturn(new CloudflarePhoto.Image(new byte[] {1}, "image/png")).when(cloudflare).improve(any(), any(), any());
        for (int i = 0; i < 20; i++) {
            mvc.perform(multipart("/ai/photo/improve").file(photo("image/jpeg")).header("Authorization", "Bearer " + t)).andExpect(status().isOk());
        }
        mvc.perform(multipart("/ai/photo/improve").file(photo("image/jpeg")).header("Authorization", "Bearer " + t))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("AI_HOURLY_LIMIT"));
        // another person is not affected
        mvc.perform(multipart("/ai/photo/improve").file(photo("image/jpeg")).header("Authorization", "Bearer " + newToken())).andExpect(status().isOk());
    }

    @Test
    void disabledIsRefused() throws Exception {
        when(cloudflare.active()).thenReturn(false);
        mvc.perform(multipart("/ai/photo/improve").file(photo("image/jpeg")).header("Authorization", "Bearer " + newToken()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
    }
}
