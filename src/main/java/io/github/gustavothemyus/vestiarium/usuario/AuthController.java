package io.github.gustavothemyus.vestiarium.usuario;

import io.github.gustavothemyus.vestiarium.usuario.AuthDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/registrar")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResposta registrar(@Valid @RequestBody RegistrarRequest req) {
        return service.registrar(req);
    }

    @PostMapping("/login")
    public TokenResposta login(@Valid @RequestBody LoginRequest req) {
        return service.login(req);
    }

    @PostMapping("/google")
    public TokenResposta google(@Valid @RequestBody GoogleRequest req) {
        return service.entrarComGoogle(req.credential());
    }

    /** O front pergunta aqui se o login com Google existe e qual e o ID do cliente (publico). */
    @GetMapping("/google/config")
    public GoogleConfigResposta googleConfig() {
        return service.configGoogle();
    }
}
