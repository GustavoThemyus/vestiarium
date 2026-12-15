package io.github.gustavothemyus.vestiarium.sugestao;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/sugestoes")
public class SugestaoController {

    private final SugestaoService service;

    public SugestaoController(SugestaoService service) {
        this.service = service;
    }

    /** Gera até 5 looks. Não grava nada: quem aceita um look chama POST /looks. */
    @PostMapping
    public SugestaoResposta sugerir(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody SugestaoRequest req) {
        return service.sugerir(usuarioId, req);
    }
}
