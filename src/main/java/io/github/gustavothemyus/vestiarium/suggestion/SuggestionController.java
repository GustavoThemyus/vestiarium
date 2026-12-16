package io.github.gustavothemyus.vestiarium.suggestion;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/suggestions")
public class SuggestionController {

    private final SuggestionService service;
    private final io.github.gustavothemyus.vestiarium.preference.LearningService learning;

    public SuggestionController(SuggestionService service,
                              io.github.gustavothemyus.vestiarium.preference.LearningService learning) {
        this.service = service;
        this.learning = learning;
    }

    public record RefusalRequest(@jakarta.validation.constraints.NotEmpty(message = "Informe as peças do look") java.util.List<Long> pieceIds) {
    }

    /** Gera até 5 looks. Não grava nada: quem aceita um look chama POST /looks. */
    @PostMapping
    public SuggestionResponse suggest(@AuthenticationPrincipal Long userId, @Valid @RequestBody SuggestionRequest req) {
        return service.suggest(userId, req);
    }

    /** RN-22: "não gostei" de um look sugerido tira 1 de cada par de cores dele. Nunca cria "não gosta" sozinha. */
    @PostMapping("/refuse")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void refuse(@AuthenticationPrincipal Long userId, @Valid @RequestBody RefusalRequest req) {
        learning.refuse(userId, req.pieceIds());
    }
}
