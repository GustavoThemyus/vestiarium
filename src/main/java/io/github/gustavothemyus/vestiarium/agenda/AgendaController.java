package io.github.gustavothemyus.vestiarium.agenda;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/agenda")
public class AgendaController {

    private final AgendaService service;

    public AgendaController(AgendaService service) {
        this.service = service;
    }

    @GetMapping
    public List<AgendaDia> proximosDias(@AuthenticationPrincipal Long usuarioId,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio) {
        return service.proximosDias(usuarioId, inicio);
    }

    @PutMapping("/{data}")
    public AgendaDia agendar(@AuthenticationPrincipal Long usuarioId,
                             @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                             @Valid @RequestBody AgendaRequest req) {
        return service.agendar(usuarioId, data, req);
    }

    @DeleteMapping("/{data}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@AuthenticationPrincipal Long usuarioId,
                        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        service.remover(usuarioId, data);
    }
}
