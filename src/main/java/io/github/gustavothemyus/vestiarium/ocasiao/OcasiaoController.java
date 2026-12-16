package io.github.gustavothemyus.vestiarium.ocasiao;

import io.github.gustavothemyus.vestiarium.catalogo.CatalogoController.AtivoRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/ocasioes")
public class OcasiaoController {

    private final OcasiaoService service;

    public OcasiaoController(OcasiaoService service) {
        this.service = service;
    }

    @GetMapping
    public List<OcasiaoResposta> listar(@AuthenticationPrincipal Long usuarioId,
                                        @RequestParam(defaultValue = "false") boolean incluirInativas) {
        return service.listar(usuarioId, incluirInativas);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OcasiaoResposta criar(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody OcasiaoRequest req) {
        return service.criar(usuarioId, req);
    }

    @PutMapping("/{id}")
    public OcasiaoResposta atualizar(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                                     @Valid @RequestBody OcasiaoRequest req) {
        return service.atualizar(usuarioId, id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        service.excluir(usuarioId, id);
    }

    @PatchMapping("/{id}/ativo")
    public OcasiaoResposta definirAtivo(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                                        @Valid @RequestBody AtivoRequest req) {
        return service.definirAtivo(usuarioId, id, req.ativo());
    }
}
