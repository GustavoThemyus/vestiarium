package io.github.gustavothemyus.vestiarium.photo;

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
public class PhotoController {

    private final ObjectProvider<PhotoStorage> storage;

    public PhotoController(ObjectProvider<PhotoStorage> storage) {
        this.storage = storage;
    }

    @GetMapping("/fotos/{id}")
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        if (!(storage.getObject() instanceof DatabasePhotoStorage database)) {
            return ResponseEntity.notFound().build();
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
        return database.find(uuid)
                .map(img -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(img.type()))
                        // a URL muda a cada foto nova, entao o navegador pode guardar por um ano
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                        .body(img.content()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
