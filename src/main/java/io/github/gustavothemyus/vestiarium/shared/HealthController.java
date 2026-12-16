package io.github.gustavothemyus.vestiarium.shared;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Verificacao de vida para o Render (sem banco, sem login). */
@RestController
public class HealthController {

    @GetMapping({"/health", "/saude"}) // /saude: endereco antigo, ainda usado por monitor externo
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
