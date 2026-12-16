package io.github.gustavothemyus.vestiarium.photo;

import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Supabase Storage through the REST API, with the service key (kept on the server, never on the front end). */
public class SupabasePhotoStorage implements PhotoStorage {

    private static final Logger log = LoggerFactory.getLogger(SupabasePhotoStorage.class);

    private final RestClient http;
    private final String baseUrl;
    private final String bucket;

    public SupabasePhotoStorage(String supabaseUrl, String serviceKey, String bucket) {
        this.baseUrl = supabaseUrl.replaceAll("/+$", "");
        this.bucket = bucket;
        this.http = RestClient.builder()
                .baseUrl(this.baseUrl + "/storage/v1/object")
                .defaultHeader("Authorization", "Bearer " + serviceKey)
                .defaultHeader("apikey", serviceKey)
                .build();
    }

    @Override
    public String upload(Long userId, byte[] bytes, String contentType) {
        String extension = contentType.substring(contentType.indexOf('/') + 1).replace("jpeg", "jpg");
        // path with a UUID: the URL is public, so it cannot be guessable
        String path = userId + "/" + java.util.UUID.randomUUID() + "." + extension;
        try {
            http.post().uri("/{bucket}/{caminho}", bucket, path)
                    .contentType(MediaType.parseMediaType(contentType))
                    .header("x-upsert", "true")
                    .body(bytes)
                    .retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.error("Falha ao enviar foto ao Supabase: {}", e.getMessage());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "PHOTO_FAILED",
                    "Não consegui guardar a foto agora. Tente de novo em instantes.", null);
        }
        return publicUrl(path);
    }

    @Override
    public void removeItem(String url) {
        String prefix = publicUrl("");
        if (url == null || !url.startsWith(prefix)) {
            return; // photo from another origin: not ours to delete
        }
        try {
            http.delete().uri("/{bucket}/{caminho}", bucket, url.substring(prefix.length()))
                    .retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Nao consegui apagar a foto antiga: {}", e.getMessage());
        }
    }

    private String publicUrl(String path) {
        return baseUrl + "/storage/v1/object/public/" + bucket + "/" + path;
    }
}
