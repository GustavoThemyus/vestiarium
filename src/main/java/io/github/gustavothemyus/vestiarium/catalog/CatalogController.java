package io.github.gustavothemyus.vestiarium.catalog;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Routes: /catalogs/{categories|colors|patterns|fabrics|sleeve-lengths}. There is no DELETE (RN-25). */
@RestController
@RequestMapping("/catalogs/{route}")
public class CatalogController {

    public record ActiveRequest(@NotNull(message = "Informe ativo") Boolean active) {
    }

    private final CatalogService service;

    public CatalogController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    public List<CatalogResponse> list(@AuthenticationPrincipal Long userId, @PathVariable String route,
                                         @RequestParam(defaultValue = "false") boolean includeInactiveOnes) {
        return service.list(type(route), userId, includeInactiveOnes);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogResponse create(@AuthenticationPrincipal Long userId, @PathVariable String route,
                                  @Valid @RequestBody CatalogRequest req) {
        return service.create(type(route), userId, req);
    }

    @PutMapping("/{id}")
    public CatalogResponse update(@AuthenticationPrincipal Long userId, @PathVariable String route,
                                      @PathVariable Long id, @Valid @RequestBody CatalogRequest req) {
        return service.update(type(route), userId, id, req);
    }

    @PatchMapping("/{id}/active")
    public CatalogResponse setActive(@AuthenticationPrincipal Long userId, @PathVariable String route,
                                         @PathVariable Long id, @Valid @RequestBody ActiveRequest req) {
        return service.setActive(type(route), userId, id, req.active());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Long userId, @PathVariable String route, @PathVariable Long id) {
        service.remove(type(route), userId, id);
    }

    private static CatalogType type(String route) {
        return CatalogType.byRoute(route).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                "CATALOGO_DESCONHECIDO", Lang.t("Catálogo desconhecido: {0}", route), null));
    }
}
