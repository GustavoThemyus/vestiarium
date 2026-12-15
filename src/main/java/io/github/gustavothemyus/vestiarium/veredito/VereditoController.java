package io.github.gustavothemyus.vestiarium.veredito;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/vereditos")
public class VereditoController {

    private final VereditoService service;

    public VereditoController(VereditoService service) {
        this.service = service;
    }

    @GetMapping
    public List<VereditoResposta> listar(@AuthenticationPrincipal Long usuarioId,
                                         @RequestParam(required = false) Long pecaId) {
        return service.listar(usuarioId, pecaId);
    }

    @PostMapping
    public VereditoResposta registrar(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody VereditoRequest req) {
        return service.registrar(usuarioId, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        service.remover(usuarioId, id);
    }
}
