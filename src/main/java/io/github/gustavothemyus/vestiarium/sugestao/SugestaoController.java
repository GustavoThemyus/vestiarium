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
    private final io.github.gustavothemyus.vestiarium.preferencia.AprendizadoService aprendizado;

    public SugestaoController(SugestaoService service,
                              io.github.gustavothemyus.vestiarium.preferencia.AprendizadoService aprendizado) {
        this.service = service;
        this.aprendizado = aprendizado;
    }

    public record RecusaRequest(@jakarta.validation.constraints.NotEmpty(message = "Informe as peças do look") java.util.List<Long> pecaIds) {
    }

    /** Gera até 5 looks. Não grava nada: quem aceita um look chama POST /looks. */
    @PostMapping
    public SugestaoResposta sugerir(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody SugestaoRequest req) {
        return service.sugerir(usuarioId, req);
    }

    /** RN-22: "não gostei" de um look sugerido tira 1 de cada par de cores dele. Nunca cria "não gosta" sozinha. */
    @PostMapping("/recusar")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void recusar(@AuthenticationPrincipal Long usuarioId, @Valid @RequestBody RecusaRequest req) {
        aprendizado.recusar(usuarioId, req.pecaIds());
    }
}
