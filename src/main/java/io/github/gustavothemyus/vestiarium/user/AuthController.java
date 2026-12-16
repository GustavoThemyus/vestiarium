package io.github.gustavothemyus.vestiarium.user;

import io.github.gustavothemyus.vestiarium.user.AuthDtos.*;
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

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest req) {
        return service.register(req);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return service.login(req);
    }

    @PostMapping("/google")
    public TokenResponse google(@Valid @RequestBody GoogleRequest req) {
        return service.signInWithGoogle(req.credential());
    }

    /** The front end asks here whether Google sign-in exists and what the (public) client ID is. */
    @GetMapping("/google/config")
    public GoogleConfigResponse googleConfig() {
        return service.googleConfigValue();
    }
}
