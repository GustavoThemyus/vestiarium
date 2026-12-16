package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.shared.Lang;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Asks FLUX.2 klein on Cloudflare Workers AI, which has a free daily allowance, to redo a piece photo. Only
 * enabled with CLOUDFLARE_ACCOUNT_ID and CLOUDFLARE_API_TOKEN; the token stays on the server.
 */
@Component
public class CloudflarePhoto {

    public record Image(byte[] bytes, String type) {
    }

    private static final Logger log = LoggerFactory.getLogger(CloudflarePhoto.class);
    /** The model only takes input images smaller than 512x512. */
    static final int MAX_INPUT_SIDE = 511;

    private final String account;
    private final String token;
    private final String model;
    private final String base;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public CloudflarePhoto(@Value("${vestiarium.cloudflare.account-id:}") String account,
                           @Value("${vestiarium.cloudflare.api-token:}") String token,
                           @Value("${vestiarium.cloudflare.model:@cf/black-forest-labs/flux-2-klein-4b}") String model,
                           @Value("${vestiarium.cloudflare.url:https://api.cloudflare.com/client/v4}") String base,
                           ObjectMapper json) {
        this.account = account == null ? "" : account.trim();
        this.token = token == null ? "" : token.trim();
        this.model = model;
        this.base = base;
        this.json = json;
    }

    public boolean active() {
        return !account.isEmpty() && !token.isEmpty();
    }

    public Image improve(byte[] photo, String photoType, String prompt) {
        try {
            String boundary = "vestiarium-" + UUID.randomUUID();
            HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/accounts/" + account + "/ai/run/" + model))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArrays(form(boundary, shrink(photo), photoType, prompt)))
                    .build();
            HttpResponse<byte[]> r = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (r.statusCode() != 200) {
                String reason = reasonOf(r.body());
                log.warn("Cloudflare refused the photo: status {} model {}: {}", r.statusCode(), model, reason);
                boolean quota = r.statusCode() == 429;
                throw new BusinessException(quota ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY,
                        quota ? "AI_QUOTA_EXHAUSTED" : "AI_ERROR",
                        Lang.t("A Cloudflare recusou o pedido (erro {0}): {1}", r.statusCode(), reason), null);
            }
            return extract(r.body(), r.headers().firstValue("Content-Type").orElse(""));
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed();
        } catch (Exception e) {
            log.warn("Cloudflare call failed", e);
            throw failed();
        }
    }

    private static BusinessException failed() {
        return new BusinessException(HttpStatus.BAD_GATEWAY, "AI_ERROR", "A IA não conseguiu melhorar a foto agora.", null);
    }

    private List<byte[]> form(String boundary, byte[] photo, String photoType, String prompt) {
        StringBuilder head = new StringBuilder();
        field(head, boundary, "prompt", prompt);
        field(head, boundary, "width", "768");
        field(head, boundary, "height", "960"); // 4:5
        head.append("--").append(boundary).append("\r\n")
                .append("Content-Disposition: form-data; name=\"input_image_0\"; filename=\"peca\"\r\n")
                .append("Content-Type: ").append(photoType).append("\r\n\r\n");
        return List.of(head.toString().getBytes(StandardCharsets.UTF_8), photo,
                ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private static void field(StringBuilder out, String boundary, String name, String value) {
        out.append("--").append(boundary).append("\r\n")
                .append("Content-Disposition: form-data; name=\"").append(name).append("\"\r\n\r\n")
                .append(value).append("\r\n");
    }

    /** JPEG with the longest side within the model's limit; what Java cannot read (WebP) goes as it came. */
    static byte[] shrink(byte[] photo) throws IOException {
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(photo));
        if (source == null) {
            return photo;
        }
        int longest = Math.max(source.getWidth(), source.getHeight());
        if (longest <= MAX_INPUT_SIDE) {
            return photo;
        }
        int width = Math.max(1, source.getWidth() * MAX_INPUT_SIDE / longest);
        int height = Math.max(1, source.getHeight() * MAX_INPUT_SIDE / longest);
        BufferedImage small = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, width, height, Color.WHITE, null);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(small, "jpeg", out);
        return out.toByteArray();
    }

    private String reasonOf(byte[] body) {
        String message;
        try {
            message = json.readTree(body).path("errors").path(0).path("message").asString("");
        } catch (RuntimeException e) {
            message = "";
        }
        message = message.replace(token, "***").replace(account, "***");
        return message.length() > 220 ? message.substring(0, 220) + "…" : message;
    }

    /** The image comes as base64 in result.image (or image), or as the bytes themselves. */
    private Image extract(byte[] body, String contentType) {
        byte[] bytes = body;
        if (!contentType.startsWith("image/")) {
            JsonNode root = json.readTree(body);
            String data = root.path("result").path("image").asString(root.path("image").asString(""));
            if (data.isEmpty()) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_NO_IMAGE",
                        "A IA não devolveu uma imagem. Use a foto padronizada.", null);
            }
            bytes = Base64.getDecoder().decode(data);
        }
        boolean png = bytes.length > 1 && (bytes[0] & 0xff) == 0x89 && bytes[1] == 'P';
        return new Image(bytes, png ? "image/png" : "image/jpeg");
    }
}
