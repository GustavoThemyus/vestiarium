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

/**
 * Serves the photos stored in the database. Public: the id is a random UUID and the <img> tag sends no token.
 */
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
                        // the URL changes with every new photo, so the browser can keep it for a year
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                        .body(img.content()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
