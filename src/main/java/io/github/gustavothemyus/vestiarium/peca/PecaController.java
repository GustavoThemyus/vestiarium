package io.github.gustavothemyus.vestiarium.peca;

import io.github.gustavothemyus.vestiarium.shared.PaginaResposta;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/pecas")
public class PecaController {

    public record DisponibilidadeRequest(@NotNull(message = "Informe disponivel") Boolean disponivel) {
    }

    private final PecaService service;

    public PecaController(PecaService service) {
        this.service = service;
    }

    @GetMapping
    public PaginaResposta<PecaResposta> listar(@AuthenticationPrincipal Long usuarioId,
                                               @RequestParam(required = false) Long categoria,
                                               @RequestParam(required = false) Slot slot,
                                               @RequestParam(required = false) Integer formalidadeMin,
                                               @RequestParam(required = false) Integer formalidadeMax,
                                               @RequestParam(required = false) Integer faixaTermica,
                                               @RequestParam(required = false) Long corPrimaria,
                                               @RequestParam(required = false) Long estampa,
                                               @RequestParam(required = false) Long tecido,
                                               @RequestParam(required = false) Long comprimentoManga,
                                               @RequestParam(required = false) List<Long> etiquetas,
                                               @RequestParam(required = false) Boolean disponivel,
                                               @RequestParam(required = false) String busca,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        var filtro = new PecaFiltro(categoria, slot, formalidadeMin, formalidadeMax, faixaTermica, corPrimaria,
                estampa, tecido, comprimentoManga, etiquetas, disponivel, busca);
        return service.listar(usuarioId, filtro, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PecaResposta criar(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody PecaRequest req) {
        return service.criar(usuarioId, req);
    }

    @GetMapping("/{id}")
    public PecaResposta detalhar(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id) {
        return service.detalhar(usuarioId, id);
    }

    @PutMapping("/{id}")
    public PecaResposta atualizar(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                                  @Valid @RequestBody PecaRequest req) {
        return service.atualizar(usuarioId, id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                        @RequestParam(defaultValue = "false") boolean confirmar) {
        service.excluir(usuarioId, id, confirmar);
    }

    @PostMapping(value = "/{id}/foto", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public PecaResposta foto(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                             @RequestParam("arquivo") org.springframework.web.multipart.MultipartFile arquivo)
            throws java.io.IOException {
        return service.definirFoto(usuarioId, id, arquivo.getBytes());
    }

    @PatchMapping("/{id}/disponibilidade")
    public PecaResposta disponibilidade(@AuthenticationPrincipal Long usuarioId, @PathVariable Long id,
                                        @Valid @RequestBody DisponibilidadeRequest req) {
        return service.definirDisponibilidade(usuarioId, id, req.disponivel());
    }
}
