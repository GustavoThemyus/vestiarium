package io.github.gustavothemyus.vestiarium.stats;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/stats")
public class StatsController {

    private final StatsService service;

    public StatsController(StatsService service) {
        this.service = service;
    }

    @GetMapping
    public StatsResponse calculate(@AuthenticationPrincipal Long userId,
                                        @RequestParam(defaultValue = "false") boolean neverUsedOnes) {
        return service.calculate(userId, neverUsedOnes);
    }
}
