package io.github.gustavothemyus.vestiarium.user;

import io.github.gustavothemyus.vestiarium.user.AccountDtos.*;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/account")
public class AccountController {

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @GetMapping
    public AccountResponse view(@AuthenticationPrincipal Long userId) {
        return service.view(userId);
    }

    @PutMapping
    public AccountResponse rename(@AuthenticationPrincipal Long userId, @Valid @RequestBody NameRequest req) {
        return service.rename(userId, req.name());
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void password(@AuthenticationPrincipal Long userId, @Valid @RequestBody PasswordRequest req) {
        service.changePassword(userId, req.currentPassword(), req.newPassword());
    }

    @PostMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AccountResponse photo(@AuthenticationPrincipal Long userId,
                              @RequestParam("file") MultipartFile file) throws IOException {
        return service.setPhoto(userId, file.getBytes());
    }

    @DeleteMapping("/photo")
    public AccountResponse removePhoto(@AuthenticationPrincipal Long userId) {
        return service.removePhoto(userId);
    }
}
