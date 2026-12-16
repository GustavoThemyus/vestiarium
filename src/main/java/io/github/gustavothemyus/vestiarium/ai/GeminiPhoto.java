package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.shared.Lang;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(GeminiPhoto.class);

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
            if (r.statusCode() != 200) {
                String reason = reasonOf(r.body());
                log.warn("Gemini refused the photo: status {} model {}: {}", r.statusCode(), model, reason);
                boolean quota = r.statusCode() == 429 || r.statusCode() == 403;
                throw new BusinessException(quota ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY,
                        quota ? "AI_QUOTA_EXHAUSTED" : "AI_ERROR",
                        Lang.t("O Gemini recusou o pedido (erro {0}): {1}", r.statusCode(), reason), null);
            }
            return extract(json.readTree(r.body()));
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_ERROR", "O Gemini não respondeu a tempo.", null);
        } catch (Exception e) {
            log.warn("Gemini call failed", e);
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_ERROR", "O Gemini não conseguiu melhorar a foto agora.", null);
        }
    }

    /** Google's own explanation (wrong model, no billing, invalid key), without the key and not too long. */
    private String reasonOf(String body) {
        String message;
        try {
            message = json.readTree(body).path("error").path("message").asString("");
        } catch (RuntimeException e) {
            message = "";
        }
        message = message.replace(key, "***");
        return message.length() > 220 ? message.substring(0, 220) + "…" : message;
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
