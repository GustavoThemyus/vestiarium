package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/ai/photo")
public class AiPhotoController {

    public record Config(boolean active, String provider) {
    }

    public record ImageResponse(String image, String type) {
    }

    private static final int MAX_PER_HOUR = 20;
    private static final Set<String> TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final GeminiPhoto gemini;
    private final Map<Long, Deque<Instant>> usages = new HashMap<>();

    private final CloudflarePhoto cloudflare;

    public AiPhotoController(GeminiPhoto gemini, CloudflarePhoto cloudflare) {
        this.gemini = gemini;
        this.cloudflare = cloudflare;
    }

    /** The front end only shows the button when this returns active = true. */
    @GetMapping("/config")
    public Config config() {
        String provider = cloudflare.active() ? "Cloudflare" : "Google Gemini";
        return new Config(cloudflare.active() || gemini.active(), provider);
    }

    @PostMapping(value = "/improve", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImageResponse improve(@AuthenticationPrincipal Long userId, @RequestPart("file") MultipartFile file,
                                 @RequestParam(required = false) Slot slot) throws IOException {
        if (!cloudflare.active() && !gemini.active()) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "AI_UNAVAILABLE", "A melhoria de foto com IA não está ativa", null);
        }
        String type = file.getContentType();
        if (type == null || !TYPES.contains(type)) {
            throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "PHOTO_TYPE_INVALID", "Envie uma foto JPEG, PNG ou WebP", "file");
        }
        throttle(userId);
        String prompt = PhotoPrompt.of(slot);
        GeminiPhoto.Image img = cloudflare.active()
                ? cloudflare.improve(file.getBytes(), type, prompt)
                : gemini.improve(file.getBytes(), type, prompt);
        return new ImageResponse(Base64.getEncoder().encodeToString(img.bytes()), img.type());
    }

    /** Protects the free quota: at most 20 requests per hour per person. */
    private synchronized void throttle(Long userId) {
        Deque<Instant> queue = usages.computeIfAbsent(userId, k -> new ArrayDeque<>());
        Instant cutoff = Instant.now().minus(Duration.ofHours(1));
        while (!queue.isEmpty() && queue.peekFirst().isBefore(cutoff)) {
            queue.pollFirst();
        }
        if (queue.size() >= MAX_PER_HOUR) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "AI_HOURLY_LIMIT",
                    "Você já pediu 20 melhorias na última hora. Tente de novo daqui a pouco.", null);
        }
        queue.addLast(Instant.now());
    }
}
