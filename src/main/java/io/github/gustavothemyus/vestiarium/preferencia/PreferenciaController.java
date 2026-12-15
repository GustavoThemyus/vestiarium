package io.github.gustavothemyus.vestiarium.preferencia;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/preferencias/cores")
public class PreferenciaController {

    private final PreferenciaService service;

    public PreferenciaController(PreferenciaService service) {
        this.service = service;
    }

    @GetMapping
    public PreferenciasResposta listar(@AuthenticationPrincipal Long usuarioId) {
        return service.listar(usuarioId);
    }

    @PostMapping
    public PreferenciasResposta.Preferencia marcar(@AuthenticationPrincipal Long usuarioId,
                                                   @Valid @RequestBody PreferenciaRequest req) {
        return service.marcar(usuarioId, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        service.remover(usuarioId, id);
    }
}
