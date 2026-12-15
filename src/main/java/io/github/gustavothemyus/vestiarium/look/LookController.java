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

    public record FavoritoRequest(@NotNull(message = "Informe favorito") Boolean favorito) {
    }

    private final LookService service;

    public LookController(LookService service) {
        this.service = service;
    }

    @GetMapping
    public List<LookResposta> listar(@AuthenticationPrincipal Long usuarioId,
                                     @RequestParam(defaultValue = "false") boolean favoritos) {
        return service.listar(usuarioId, favoritos);
    }

    @GetMapping("/{id}")
    public LookResposta detalhar(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        return service.detalhar(usuarioId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LookResposta criar(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody LookRequest req) {
        return service.criar(usuarioId, req);
    }

    @PutMapping("/{id}")
    public LookResposta atualizar(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                                  @Valid @RequestBody LookRequest req) {
        return service.atualizar(usuarioId, id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        service.excluir(usuarioId, id);
    }

    @PatchMapping("/{id}/favorito")
    public LookResposta favorito(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                                 @Valid @RequestBody FavoritoRequest req) {
        return service.favoritar(usuarioId, id, req.favorito());
    }

    @PostMapping("/{id}/usar")
    public LookResposta usar(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        return service.usar(usuarioId, id);
    }

    @PostMapping("/{id}/liberar")
    public LookResposta liberar(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        return service.liberar(usuarioId, id);
    }
}
