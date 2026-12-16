package io.github.gustavothemyus.vestiarium.usuario;

import io.github.gustavothemyus.vestiarium.usuario.ContaDtos.*;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/conta")
public class ContaController {

    private final ContaService service;

    public ContaController(ContaService service) {
        this.service = service;
    }

    @GetMapping
    public ContaResposta ver(@AuthenticationPrincipal Long usuarioId) {
        return service.ver(usuarioId);
    }

    @PutMapping
    public ContaResposta renomear(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody NomeRequest req) {
        return service.renomear(usuarioId, req.nome());
    }

    @PutMapping("/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void senha(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody SenhaRequest req) {
        service.trocarSenha(usuarioId, req.senhaAtual(), req.novaSenha());
    }

    @PostMapping(value = "/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ContaResposta foto(@AuthenticationPrincipal Long usuarioId,
                              @RequestParam("arquivo") MultipartFile arquivo) throws IOException {
        return service.definirFoto(usuarioId, arquivo.getBytes());
    }

    @DeleteMapping("/foto")
    public ContaResposta removerFoto(@AuthenticationPrincipal Long usuarioId) {
        return service.removerFoto(usuarioId);
    }
}
