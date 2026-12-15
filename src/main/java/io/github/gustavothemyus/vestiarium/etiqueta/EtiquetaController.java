package io.github.gustavothemyus.vestiarium.etiqueta;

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
@RequestMapping("/etiquetas")
public class EtiquetaController {

    public record EtiquetaRequest(
            @NotBlank(message = "Informe o nome") @Size(max = 60, message = "Nome com no máximo 60 caracteres")
            String nome) {
    }

    public record EtiquetaResposta(Long id, String nome) {
        static EtiquetaResposta de(Etiqueta e) {
            return new EtiquetaResposta(e.getId(), e.getNome());
        }
    }

    private final EtiquetaRepository repo;

    public EtiquetaController(EtiquetaRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<EtiquetaResposta> listar(@AuthenticationPrincipal Long usuarioId) {
        return repo.findByUsuarioIdOrderByNomeAsc(usuarioId).stream().map(EtiquetaResposta::de).toList();
    }

    @PostMapping
    public ResponseEntity<EtiquetaResposta> criar(@AuthenticationPrincipal Long usuarioId,
                                                  @Valid @RequestBody EtiquetaRequest req) {
        String nome = req.nome().trim();
        var existente = repo.findByUsuarioIdAndNomeIgnoreCase(usuarioId, nome);
        if (existente.isPresent()) {
            return ResponseEntity.ok(EtiquetaResposta.de(existente.get()));
        }
        try {
            Etiqueta nova = repo.saveAndFlush(new Etiqueta(usuarioId, nome));
            return ResponseEntity.status(HttpStatus.CREATED).body(EtiquetaResposta.de(nova));
        } catch (DataIntegrityViolationException corrida) {
            return ResponseEntity.ok(EtiquetaResposta.de(
                    repo.findByUsuarioIdAndNomeIgnoreCase(usuarioId, nome).orElseThrow()));
        }
    }
}
