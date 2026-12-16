package io.github.gustavothemyus.vestiarium.look;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/looks")
public class LookController {

    public record FavoriteRequest(@NotNull(message = "Informe favorito") Boolean favorite) {
    }

    private final LookService service;

    public LookController(LookService service) {
        this.service = service;
    }

    @GetMapping
    public List<LookResponse> list(@AuthenticationPrincipal Long userId,
                                     @RequestParam(defaultValue = "false") boolean favorites) {
        return service.list(userId, favorites);
    }

    @GetMapping("/{id}")
    public LookResponse detail(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.detail(userId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LookResponse create(@AuthenticationPrincipal Long userId, @Valid @RequestBody LookRequest req) {
        return service.create(userId, req);
    }

    @PutMapping("/{id}")
    public LookResponse update(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                  @Valid @RequestBody LookRequest req) {
        return service.update(userId, id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        service.remove(userId, id);
    }

    @PatchMapping("/{id}/favorite")
    public LookResponse favorite(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                 @Valid @RequestBody FavoriteRequest req) {
        return service.markFavorite(userId, id, req.favorite());
    }

    @PostMapping("/{id}/use")
    public LookResponse use(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.use(userId, id);
    }

    @PostMapping("/{id}/release")
    public LookResponse release(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.release(userId, id);
    }
}
