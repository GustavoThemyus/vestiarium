package io.github.gustavothemyus.vestiarium.piece;

import io.github.gustavothemyus.vestiarium.shared.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/pieces")
public class PieceController {

    public record AvailabilityRequest(@NotNull(message = "Informe disponivel") Boolean available) {
    }

    private final PieceService service;

    public PieceController(PieceService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<PieceResponse> list(@AuthenticationPrincipal Long userId,
                                               @RequestParam(required = false) Long category,
                                               @RequestParam(required = false) Slot slot,
                                               @RequestParam(required = false) Integer formalityMin,
                                               @RequestParam(required = false) Integer formalityMax,
                                               @RequestParam(required = false) Integer thermalBand,
                                               @RequestParam(required = false) Long primaryColor,
                                               @RequestParam(required = false) Long pattern,
                                               @RequestParam(required = false) Long fabric,
                                               @RequestParam(required = false) Long sleeveLength,
                                               @RequestParam(required = false) List<Long> tags,
                                               @RequestParam(required = false) Boolean available,
                                               @RequestParam(required = false) String search,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        var filter = new PieceFilter(category, slot, formalityMin, formalityMax, thermalBand, primaryColor,
                pattern, fabric, sleeveLength, tags, available, search);
        return service.list(userId, filter, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PieceResponse create(@AuthenticationPrincipal Long userId, @Valid @RequestBody PieceRequest req) {
        return service.create(userId, req);
    }

    @GetMapping("/{id}")
    public PieceResponse detail(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.detail(userId, id);
    }

    @PutMapping("/{id}")
    public PieceResponse update(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                  @Valid @RequestBody PieceRequest req) {
        return service.update(userId, id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                        @RequestParam(defaultValue = "false") boolean confirm) {
        service.remove(userId, id, confirm);
    }

    @PostMapping(value = "/{id}/photo", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public PieceResponse photo(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                             @RequestParam("file") org.springframework.web.multipart.MultipartFile file)
            throws java.io.IOException {
        return service.setPhoto(userId, id, file.getBytes());
    }

    @PatchMapping("/{id}/availability")
    public PieceResponse availability(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                        @Valid @RequestBody AvailabilityRequest req) {
        return service.setAvailability(userId, id, req.available());
    }
}
