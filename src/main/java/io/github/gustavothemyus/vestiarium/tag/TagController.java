package io.github.gustavothemyus.vestiarium.tag;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Etiquetas livres (RF-07). Criar com nome que ja existe devolve a existente (200) em vez de erro. */
@RestController
@RequestMapping("/tags")
public class TagController {

    public record TagRequest(
            @NotBlank(message = "Informe o nome") @Size(max = 60, message = "Nome com no máximo 60 caracteres")
            String name) {
    }

    public record TagResponse(Long id, String name) {
        static TagResponse from(Tag e) {
            return new TagResponse(e.getId(), e.getName());
        }
    }

    private final TagRepository repo;

    public TagController(TagRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<TagResponse> list(@AuthenticationPrincipal Long userId) {
        return repo.findByUserIdOrderByNameAsc(userId).stream().map(TagResponse::from).toList();
    }

    @PostMapping
    public ResponseEntity<TagResponse> create(@AuthenticationPrincipal Long userId,
                                                  @Valid @RequestBody TagRequest req) {
        String name = req.name().trim();
        var existing = repo.findByUserIdAndNameIgnoreCase(userId, name);
        if (existing.isPresent()) {
            return ResponseEntity.ok(TagResponse.from(existing.get()));
        }
        try {
            Tag newOne = repo.saveAndFlush(new Tag(userId, name));
            return ResponseEntity.status(HttpStatus.CREATED).body(TagResponse.from(newOne));
        } catch (DataIntegrityViolationException race) {
            return ResponseEntity.ok(TagResponse.from(
                    repo.findByUserIdAndNameIgnoreCase(userId, name).orElseThrow()));
        }
    }
}
