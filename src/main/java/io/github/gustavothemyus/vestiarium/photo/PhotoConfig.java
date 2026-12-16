package io.github.gustavothemyus.vestiarium.photo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration
public class PhotoConfig {

    /** Com SUPABASE_URL definido usa o bucket do Supabase; sem ele, guarda no Postgres (padrao). */
    @Bean
    PhotoStorage photoStorage(JdbcClient jdbc,
                            @Value("${vestiarium.storage.supabase-url:}") String supabaseUrl,
                            @Value("${vestiarium.storage.supabase-service-key:}") String key,
                            @Value("${vestiarium.storage.bucket}") String bucket,
                            @Value("${vestiarium.public-url}") String apiPublicUrl) {
        if (!supabaseUrl.isBlank()) {
            if (key.isBlank()) {
                throw new IllegalStateException("SUPABASE_URL definido, mas falta SUPABASE_SERVICE_KEY");
            }
            return new SupabasePhotoStorage(supabaseUrl, key, bucket);
        }
        return new DatabasePhotoStorage(jdbc, apiPublicUrl);
    }
}
