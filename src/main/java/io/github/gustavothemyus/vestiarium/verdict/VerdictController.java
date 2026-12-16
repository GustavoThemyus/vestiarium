package io.github.gustavothemyus.vestiarium.verdict;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/verdicts")
public class VerdictController {

    private final VerdictService service;

    public VerdictController(VerdictService service) {
        this.service = service;
    }

    @GetMapping
    public List<VerdictResponse> list(@AuthenticationPrincipal Long userId,
                                         @RequestParam(required = false) Long pieceId) {
        return service.list(userId, pieceId);
    }

    @PostMapping
    public VerdictResponse register(@AuthenticationPrincipal Long userId, @Valid @RequestBody VerdictRequest req) {
        return service.register(userId, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        service.removeItem(userId, id);
    }
}
