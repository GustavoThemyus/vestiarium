package io.github.gustavothemyus.vestiarium.foto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration
public class FotoConfig {

    /** Com SUPABASE_URL definido usa o bucket do Supabase; sem ele, guarda no Postgres (padrao). */
    @Bean
    FotoStorage fotoStorage(JdbcClient jdbc,
                            @Value("${vestiarium.storage.supabase-url:}") String supabaseUrl,
                            @Value("${vestiarium.storage.supabase-service-key:}") String chave,
                            @Value("${vestiarium.storage.bucket}") String bucket,
                            @Value("${vestiarium.public-url}") String urlPublicaDaApi) {
        if (!supabaseUrl.isBlank()) {
            if (chave.isBlank()) {
                throw new IllegalStateException("SUPABASE_URL definido, mas falta SUPABASE_SERVICE_KEY");
            }
            return new SupabaseFotoStorage(supabaseUrl, chave, bucket);
        }
        return new BancoFotoStorage(jdbc, urlPublicaDaApi);
    }
}
