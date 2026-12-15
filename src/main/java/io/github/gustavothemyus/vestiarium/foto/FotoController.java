package io.github.gustavothemyus.vestiarium.foto;

import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Serve as fotos guardadas no banco. Publico: o id e um UUID aleatorio e a tag <img> nao manda token. */
@RestController
public class FotoController {

    private final ObjectProvider<FotoStorage> storage;

    public FotoController(ObjectProvider<FotoStorage> storage) {
        this.storage = storage;
    }

    @GetMapping("/fotos/{id}")
    public ResponseEntity<byte[]> foto(@PathVariable String id) {
        if (!(storage.getObject() instanceof BancoFotoStorage banco)) {
            return ResponseEntity.notFound().build();
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
        return banco.buscar(uuid)
                .map(img -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(img.tipo()))
                        // a URL muda a cada foto nova, entao o navegador pode guardar por um ano
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                        .body(img.conteudo()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
