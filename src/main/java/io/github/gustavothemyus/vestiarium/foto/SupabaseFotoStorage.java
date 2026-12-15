package io.github.gustavothemyus.vestiarium.foto;

import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Supabase Storage pela API REST, com a chave de servico (fica so no servidor, nunca no front). */
public class SupabaseFotoStorage implements FotoStorage {

    private static final Logger log = LoggerFactory.getLogger(SupabaseFotoStorage.class);

    private final RestClient http;
    private final String baseUrl;
    private final String bucket;

    public SupabaseFotoStorage(String supabaseUrl, String chaveServico, String bucket) {
        this.baseUrl = supabaseUrl.replaceAll("/+$", "");
        this.bucket = bucket;
        this.http = RestClient.builder()
                .baseUrl(this.baseUrl + "/storage/v1/object")
                .defaultHeader("Authorization", "Bearer " + chaveServico)
                .defaultHeader("apikey", chaveServico)
                .build();
    }

    @Override
    public String enviar(Long usuarioId, byte[] bytes, String contentType) {
        String extensao = contentType.substring(contentType.indexOf('/') + 1).replace("jpeg", "jpg");
        // caminho com UUID: a URL e publica, entao nao pode ser adivinhavel
        String caminho = usuarioId + "/" + java.util.UUID.randomUUID() + "." + extensao;
        try {
            http.post().uri("/{bucket}/{caminho}", bucket, caminho)
                    .contentType(MediaType.parseMediaType(contentType))
                    .header("x-upsert", "true")
                    .body(bytes)
                    .retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.error("Falha ao enviar foto ao Supabase: {}", e.getMessage());
            throw new NegocioException(HttpStatus.BAD_GATEWAY, "FOTO_FALHOU",
                    "Não consegui guardar a foto agora. Tente de novo em instantes.", null);
        }
        return urlPublica(caminho);
    }

    @Override
    public void remover(String url) {
        String prefixo = urlPublica("");
        if (url == null || !url.startsWith(prefixo)) {
            return; // foto de outra origem: nao e nossa para apagar
        }
        try {
            http.delete().uri("/{bucket}/{caminho}", bucket, url.substring(prefixo.length()))
                    .retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Nao consegui apagar a foto antiga: {}", e.getMessage());
        }
    }

    private String urlPublica(String caminho) {
        return baseUrl + "/storage/v1/object/public/" + bucket + "/" + caminho;
    }
}
