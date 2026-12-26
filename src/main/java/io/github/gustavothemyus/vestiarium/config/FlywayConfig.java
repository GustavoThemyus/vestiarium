package io.github.gustavothemyus.vestiarium.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The image build starts the app once, without a database, to record what it loads. With Spring AOT the Flyway beans
 * are fixed at build time, so that run cannot turn them off and skips the migration here instead.
 */
@Configuration
class FlywayConfig {

    @Bean
    FlywayMigrationStrategy migrationStrategy(@Value("${vestiarium.flyway.skip:false}") boolean skip) {
        return flyway -> {
            if (!skip) {
                flyway.migrate();
            }
        };
    }
}
