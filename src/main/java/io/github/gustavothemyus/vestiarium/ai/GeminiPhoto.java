package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Asks Gemini to redo a piece photo as a catalog shot: piece stretched, straight, without creases, white
 * background and shadow. Only enabled with GEMINI_API_KEY; the key stays on the server and never reaches the
 * browser.
 */
@Component
public class GeminiPhoto {

    public record Image(byte[] bytes, String type) {
    }

    static final String PROMPT = "Recreate this clothing item as a clean e-commerce product photo. "
            + "Show the same garment laid flat and perfectly straightened, centered, with wrinkles and folds smoothed out. "
            + "Pure white background with a soft, realistic drop shadow underneath the garment. "
            + "Keep the exact colors, fabric texture, pattern, print, logos, buttons, zippers, stitching and every detail "
            + "of the garment unchanged. Do not add, remove or invent anything. No person, no hanger, no text.";

    private final String key;
    private final String model;
    private final String base;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public GeminiPhoto(@Value("${vestiarium.gemini.api-key:}") String key,
                      @Value("${vestiarium.gemini.model:gemini-2.5-flash-image}") String model,
                      @Value("${vestiarium.gemini.url:https://generativelanguage.googleapis.com/v1beta}") String base,
                      ObjectMapper json) {
        this.key = key == null ? "" : key.trim();
        this.model = model;
        this.base = base;
        this.json = json;
    }

    public boolean active() {
        return !key.isEmpty();
    }

    public Image improve(byte[] photo, String photoType) {
        if (!active()) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "AI_UNAVAILABLE", "A melhoria de foto com IA não está ativa", null);
        }
        try {
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("parts", List.of(
                            Map.of("text", PROMPT),
                            Map.of("inline_data", Map.of("mime_type", photoType, "data", Base64.getEncoder().encodeToString(photo)))))),
                    "generationConfig", Map.of("responseModalities", List.of("IMAGE"), "imageConfig", Map.of("aspectRatio", "4:5")));
            HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/models/" + model + ":generateContent"))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", key)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();
            HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() == 429 || r.statusCode() == 403) {
                throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_QUOTA_EXHAUSTED",
                        "A cota gratuita do Gemini acabou por agora. Tente mais tarde ou use a foto padronizada.", null);
            }
            if (r.statusCode() != 200) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_ERROR", "O Gemini não conseguiu melhorar a foto agora.", null);
            }
            return extract(json.readTree(r.body()));
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_ERROR", "O Gemini não respondeu a tempo.", null);
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_ERROR", "O Gemini não conseguiu melhorar a foto agora.", null);
        }
    }

    /** The response carries the image in candidates[0].content.parts[].inlineData (or inline_data). */
    static Image extract(JsonNode root) {
        for (JsonNode part : root.path("candidates").path(0).path("content").path("parts")) {
            JsonNode d = part.has("inlineData") ? part.get("inlineData") : part.get("inline_data");
            if (d != null && d.has("data")) {
                String type = d.has("mimeType") ? d.get("mimeType").asText() : d.path("mime_type").asText("image/png");
                return new Image(Base64.getDecoder().decode(d.get("data").asText()), type);
            }
        }
        throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_NO_IMAGE",
                "O Gemini não devolveu uma imagem (a foto pode ter sido recusada). Use a foto padronizada.", null);
    }
}
