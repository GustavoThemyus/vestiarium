package io.github.gustavothemyus.vestiarium.preference;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/preferences/colors")
public class PreferenceController {

    private final PreferenceService service;

    public PreferenceController(PreferenceService service) {
        this.service = service;
    }

    @GetMapping
    public PreferencesResponse list(@AuthenticationPrincipal Long userId) {
        return service.list(userId);
    }

    @PostMapping
    public PreferencesResponse.Preference markAs(@AuthenticationPrincipal Long userId,
                                                   @Valid @RequestBody PreferenceRequest req) {
        return service.markAs(userId, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        service.removeItem(userId, id);
    }
}
