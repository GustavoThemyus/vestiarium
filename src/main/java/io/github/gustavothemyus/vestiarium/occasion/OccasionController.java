package io.github.gustavothemyus.vestiarium.occasion;

import io.github.gustavothemyus.vestiarium.catalog.CatalogController.ActiveRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/occasions")
public class OccasionController {

    private final OccasionService service;

    public OccasionController(OccasionService service) {
        this.service = service;
    }

    @GetMapping
    public List<OccasionResponse> list(@AuthenticationPrincipal Long userId,
                                        @RequestParam(defaultValue = "false") boolean includeInactive) {
        return service.list(userId, includeInactive);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OccasionResponse create(@AuthenticationPrincipal Long userId, @Valid @RequestBody OccasionRequest req) {
        return service.create(userId, req);
    }

    @PutMapping("/{id}")
    public OccasionResponse update(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                     @Valid @RequestBody OccasionRequest req) {
        return service.update(userId, id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        service.remove(userId, id);
    }

    @PatchMapping("/{id}/active")
    public OccasionResponse setActive(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                        @Valid @RequestBody ActiveRequest req) {
        return service.setActive(userId, id, req.active());
    }
}
