package io.github.gustavothemyus.vestiarium.catalogo;

import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Rotas: /catalogos/{categorias|cores|estampas|tecidos|comprimentos-manga}. Nao existe DELETE (RN-25). */
@RestController
@RequestMapping("/catalogos/{rota}")
public class CatalogoController {

    public record AtivoRequest(@NotNull(message = "Informe ativo") Boolean ativo) {
    }

    private final CatalogoService service;

    public CatalogoController(CatalogoService service) {
        this.service = service;
    }

    @GetMapping
    public List<CatalogoResposta> listar(@AuthenticationPrincipal Long usuarioId, @PathVariable String rota,
                                         @RequestParam(defaultValue = "false") boolean incluirInativos) {
        return service.listar(tipo(rota), usuarioId, incluirInativos);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogoResposta criar(@AuthenticationPrincipal Long usuarioId, @PathVariable String rota,
                                  @Valid @RequestBody CatalogoRequest req) {
        return service.criar(tipo(rota), usuarioId, req);
    }

    @PutMapping("/{id}")
    public CatalogoResposta atualizar(@AuthenticationPrincipal Long usuarioId, @PathVariable String rota,
                                      @PathVariable Long id, @Valid @RequestBody CatalogoRequest req) {
        return service.atualizar(tipo(rota), usuarioId, id, req);
    }

    @PatchMapping("/{id}/ativo")
    public CatalogoResposta definirAtivo(@AuthenticationPrincipal Long usuarioId, @PathVariable String rota,
                                         @PathVariable Long id, @Valid @RequestBody AtivoRequest req) {
        return service.definirAtivo(tipo(rota), usuarioId, id, req.ativo());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal Long usuarioId, @PathVariable String rota, @PathVariable Long id) {
        service.excluir(tipo(rota), usuarioId, id);
    }

    private static TipoCatalogo tipo(String rota) {
        return TipoCatalogo.porRota(rota).orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                "CATALOGO_DESCONHECIDO", "Catálogo desconhecido: " + rota, null));
    }
}
