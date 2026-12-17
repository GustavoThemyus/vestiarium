package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/ai/assistant")
public class AssistantController {

    public record Config(boolean active) {
    }

    public record LookNamesRequest(@NotEmpty(message = "Escolha as peças") List<@NotNull Long> pieceIds) {
    }

    public record Names(List<String> names) {
    }

    public record Tip(String tip) {
    }

    public record Reminders(List<String> reminders) {
    }

    public record ChatRequest(@NotEmpty(message = "Escreva uma mensagem") List<TasteService.Message> messages) {
    }

    public record RankRequest(@NotEmpty(message = "Informe os looks") List<@NotEmpty(message = "Informe as peças do look") List<@NotNull Long>> looks) {
    }

    public record WeekRequest(List<AssistantService.DayForecast> days) {
    }

    public record Ranking(List<AssistantService.Ranked> order) {
    }

    public record TasteNotes(List<TasteRepository.Note> notes) {
    }

    private static final int MAX_PER_HOUR = 60;
    private static final Set<String> TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final GeminiText gemini;
    private final AssistantService service;
    private final TasteService taste;
    private final Map<Long, Deque<Instant>> usages = new HashMap<>();

    public AssistantController(GeminiText gemini, AssistantService service, TasteService taste) {
        this.gemini = gemini;
        this.service = service;
        this.taste = taste;
    }

    /** The front end only shows the AI buttons when this returns active = true. */
    @GetMapping("/config")
    public Config config() {
        return new Config(gemini.active());
    }

    @PostMapping(value = "/piece", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AssistantService.PieceSuggestion piece(@AuthenticationPrincipal Long userId,
                                                  @RequestPart("file") MultipartFile file) throws IOException {
        String type = file.getContentType();
        if (type == null || !TYPES.contains(type)) {
            throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "PHOTO_TYPE_INVALID", "Envie uma foto JPEG, PNG ou WebP", "file");
        }
        throttle(userId);
        return service.describePiece(userId, file.getBytes(), type);
    }

    @PostMapping("/look-names")
    public Names lookNames(@AuthenticationPrincipal Long userId, @Valid @RequestBody LookNamesRequest req) {
        throttle(userId);
        return new Names(service.lookNames(userId, req.pieceIds()));
    }

    @PostMapping("/look-tip/{lookId}")
    public Tip lookTip(@AuthenticationPrincipal Long userId, @PathVariable Long lookId) {
        throttle(userId);
        return new Tip(service.lookTip(userId, lookId));
    }

    @PostMapping("/day/{date}")
    public AssistantService.DayPick day(@AuthenticationPrincipal Long userId,
                                        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                        @RequestParam(required = false) Double maxTemp,
                                        @RequestParam(required = false) Double minTemp) {
        throttle(userId);
        return service.pickForDay(userId, date, maxTemp, minTemp);
    }

    @PostMapping("/week")
    public Reminders week(@AuthenticationPrincipal Long userId, @RequestBody(required = false) WeekRequest req) {
        throttle(userId);
        return new Reminders(service.weekReminders(userId, req == null ? null : req.days()));
    }

    /** What the AI learned about the person's taste. */
    @GetMapping("/taste")
    public TasteNotes tasteNotes(@AuthenticationPrincipal Long userId) {
        return new TasteNotes(taste.list(userId));
    }

    /** One turn of the training chat. */
    @PostMapping("/taste/chat")
    public TasteService.Reply tasteChat(@AuthenticationPrincipal Long userId, @Valid @RequestBody ChatRequest req) {
        throttle(userId);
        return taste.chat(userId, req.messages());
    }

    @DeleteMapping("/taste/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forget(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        taste.remove(userId, id);
    }

    @DeleteMapping("/taste")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgetAll(@AuthenticationPrincipal Long userId) {
        taste.clear(userId);
    }

    /** Orders the looks the rules proposed by the person's taste. */
    @PostMapping("/rank")
    public Ranking rank(@AuthenticationPrincipal Long userId, @Valid @RequestBody RankRequest req) {
        throttle(userId);
        return new Ranking(service.rank(userId, req.looks()));
    }

    /** Protects the free quota, shared by everyone: at most 60 questions per hour per person. */
    private synchronized void throttle(Long userId) {
        Deque<Instant> queue = usages.computeIfAbsent(userId, k -> new ArrayDeque<>());
        Instant cutoff = Instant.now().minus(Duration.ofHours(1));
        while (!queue.isEmpty() && queue.peekFirst().isBefore(cutoff)) {
            queue.pollFirst();
        }
        if (queue.size() >= MAX_PER_HOUR) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "AI_HOURLY_LIMIT",
                    "Você usou muito a IA na última hora. Tente de novo daqui a pouco.", null);
        }
        queue.addLast(Instant.now());
    }
}
