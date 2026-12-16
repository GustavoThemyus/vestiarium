package io.github.gustavothemyus.vestiarium.shared;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Liveness check for Render (no database, no login). */
@RestController
public class HealthController {

    @GetMapping({"/health", "/saude"}) // /saude: old address, still used by an external monitor
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
