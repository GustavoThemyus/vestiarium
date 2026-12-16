package io.github.gustavothemyus.vestiarium.ia;

import io.github.gustavothemyus.vestiarium.shared.NegocioException;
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
 * Pede ao Gemini para refazer a foto de uma peça como foto de catálogo: peça esticada, reta, sem amassados, fundo
 * branco e sombra. Só liga com GEMINI_API_KEY; a chave fica no servidor e nunca vai para o navegador.
 */
@Component
public class GeminiFoto {

    public record Imagem(byte[] dados, String tipo) {
    }

    static final String PROMPT = "Recreate this clothing item as a clean e-commerce product photo. "
            + "Show the same garment laid flat and perfectly straightened, centered, with wrinkles and folds smoothed out. "
            + "Pure white background with a soft, realistic drop shadow underneath the garment. "
            + "Keep the exact colors, fabric texture, pattern, print, logos, buttons, zippers, stitching and every detail "
            + "of the garment unchanged. Do not add, remove or invent anything. No person, no hanger, no text.";

    private final String chave;
    private final String modelo;
    private final String base;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public GeminiFoto(@Value("${vestiarium.gemini.api-key:}") String chave,
                      @Value("${vestiarium.gemini.modelo:gemini-2.5-flash-image}") String modelo,
                      @Value("${vestiarium.gemini.url:https://generativelanguage.googleapis.com/v1beta}") String base,
                      ObjectMapper json) {
        this.chave = chave == null ? "" : chave.trim();
        this.modelo = modelo;
        this.base = base;
        this.json = json;
    }

    public boolean ativo() {
        return !chave.isEmpty();
    }

    public Imagem melhorar(byte[] foto, String tipoDaFoto) {
        if (!ativo()) {
            throw new NegocioException(HttpStatus.NOT_FOUND, "IA_INDISPONIVEL", "A melhoria de foto com IA não está ativa", null);
        }
        try {
            Map<String, Object> corpo = Map.of(
                    "contents", List.of(Map.of("parts", List.of(
                            Map.of("text", PROMPT),
                            Map.of("inline_data", Map.of("mime_type", tipoDaFoto, "data", Base64.getEncoder().encodeToString(foto)))))),
                    "generationConfig", Map.of("responseModalities", List.of("IMAGE"), "imageConfig", Map.of("aspectRatio", "4:5")));
            HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/models/" + modelo + ":generateContent"))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", chave)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(corpo)))
                    .build();
            HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() == 429 || r.statusCode() == 403) {
                throw new NegocioException(HttpStatus.SERVICE_UNAVAILABLE, "IA_COTA_ESGOTADA",
                        "A cota gratuita do Gemini acabou por agora. Tente mais tarde ou use a foto padronizada.", null);
            }
            if (r.statusCode() != 200) {
                throw new NegocioException(HttpStatus.BAD_GATEWAY, "IA_ERRO", "O Gemini não conseguiu melhorar a foto agora.", null);
            }
            return extrair(json.readTree(r.body()));
        } catch (NegocioException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NegocioException(HttpStatus.BAD_GATEWAY, "IA_ERRO", "O Gemini não respondeu a tempo.", null);
        } catch (Exception e) {
            throw new NegocioException(HttpStatus.BAD_GATEWAY, "IA_ERRO", "O Gemini não conseguiu melhorar a foto agora.", null);
        }
    }

    /** A resposta traz a imagem em candidates[0].content.parts[].inlineData (ou inline_data). */
    static Imagem extrair(JsonNode raiz) {
        for (JsonNode parte : raiz.path("candidates").path(0).path("content").path("parts")) {
            JsonNode d = parte.has("inlineData") ? parte.get("inlineData") : parte.get("inline_data");
            if (d != null && d.has("data")) {
                String tipo = d.has("mimeType") ? d.get("mimeType").asText() : d.path("mime_type").asText("image/png");
                return new Imagem(Base64.getDecoder().decode(d.get("data").asText()), tipo);
            }
        }
        throw new NegocioException(HttpStatus.BAD_GATEWAY, "IA_SEM_IMAGEM",
                "O Gemini não devolveu uma imagem (a foto pode ter sido recusada). Use a foto padronizada.", null);
    }
}
