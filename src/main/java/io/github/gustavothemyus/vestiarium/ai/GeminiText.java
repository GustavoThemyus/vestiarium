package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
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
 * Questions to Gemini's text models, which have a free tier: the answer comes as JSON in the asked shape. When
 * the main model is busy or out of quota, the second one is tried.
 */
@Component
public class GeminiText {

    private static final Logger log = LoggerFactory.getLogger(GeminiText.class);

    private final String key;
    private final List<String> models;
    private final String base;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public GeminiText(@Value("${vestiarium.gemini.api-key:}") String key,
                      @Value("${vestiarium.gemini.text-models:gemini-3.1-flash-lite,gemini-flash-lite-latest}") String models,
                      @Value("${vestiarium.gemini.url:https://generativelanguage.googleapis.com/v1beta}") String base,
                      ObjectMapper json) {
        this.key = key == null ? "" : key.trim();
        this.models = List.of(models.split(","));
        this.base = base;
        this.json = json;
    }

    public boolean active() {
        return !key.isEmpty();
    }

    public JsonNode ask(String prompt, Map<String, Object> schema) {
        return ask(prompt, null, null, schema);
    }

    public JsonNode ask(String prompt, byte[] image, String imageType, Map<String, Object> schema) {
        if (!active()) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "AI_UNAVAILABLE", "A IA não está ativa", null);
        }
        List<Object> parts = new ArrayList<>();
        parts.add(Map.of("text", prompt));
        if (image != null) {
            parts.add(Map.of("inline_data", Map.of("mime_type", imageType, "data", Base64.getEncoder().encodeToString(image))));
        }
        String body = json.writeValueAsString(Map.of(
                "contents", List.of(Map.of("parts", parts)),
                "generationConfig", Map.of("responseMimeType", "application/json", "responseSchema", schema)));

        int status = 0;
        for (String model : models) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/models/" + model.trim() + ":generateContent"))
                        .timeout(Duration.ofSeconds(40))
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", key)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
                status = r.statusCode();
                if (status == 200) {
                    String text = json.readTree(r.body()).path("candidates").path(0).path("content").path("parts")
                            .path(0).path("text").asString("");
                    return json.readTree(text);
                }
                log.warn("Gemini text answered {} with model {}", status, model);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("Gemini text failed with model {}", model, e);
            }
        }
        if (status == 429) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_QUOTA_EXHAUSTED",
                    "A cota gratuita da IA acabou por agora. Tente daqui a pouco.", null);
        }
        throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_ERROR", "A IA não respondeu agora. Tente de novo.", null);
    }
}
