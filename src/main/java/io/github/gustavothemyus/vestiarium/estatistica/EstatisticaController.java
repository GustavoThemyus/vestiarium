package io.github.gustavothemyus.vestiarium.estatistica;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/estatisticas")
public class EstatisticaController {

    private final EstatisticaService service;

    public EstatisticaController(EstatisticaService service) {
        this.service = service;
    }

    @GetMapping
    public EstatisticaResposta calcular(@AuthenticationPrincipal Long usuarioId,
                                        @RequestParam(defaultValue = "false") boolean nuncaUsadas) {
        return service.calcular(usuarioId, nuncaUsadas);
    }
}
