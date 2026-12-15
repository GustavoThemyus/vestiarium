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
}
