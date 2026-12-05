package com.eco.bird.birdcatalog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;

@Slf4j
@Order(0)
@Component
@RequiredArgsConstructor
public class BirdCatalogSchemaInitializer implements ApplicationRunner {
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(
                    connection,
                    new EncodedResource(new ClassPathResource("bird_catalog.sql"), StandardCharsets.UTF_8));
            ensureObservationColumns();
            migrateLegacyCheckins();
            log.info("Bird catalog schema and representative species are ready");
        } catch (Exception exception) {
            log.warn("Bird catalog initialization skipped: {}", exception.getMessage());
        }
    }

    private void ensureObservationColumns() {
        if (countColumn("bird_observations", "session_id") == 0) {
            jdbc.execute("ALTER TABLE bird_observations "
                    + "ADD COLUMN session_id BIGINT UNSIGNED NULL AFTER species_id");
        }
        if (countColumn("bird_observations", "photo_url") == 0) {
            jdbc.execute("ALTER TABLE bird_observations "
                    + "ADD COLUMN photo_url VARCHAR(255) NOT NULL DEFAULT '' AFTER note");
        }
    }

    private Integer countColumn(String table, String column) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                """, Integer.class, table, column);
        return count == null ? 0 : count;
    }

    private void migrateLegacyCheckins() {
        try {
            jdbc.update("""
                    INSERT INTO bird_observations
                      (user_id, species_id, observed_at, location, quantity, note, created_at)
                    SELECT c.user_id, s.id, DATE(c.created_at), '', 1, '', c.created_at
                    FROM checkins c
                    JOIN bird_species s ON s.common_name = c.bird_name
                    WHERE NOT EXISTS (
                      SELECT 1
                      FROM bird_observations o
                      WHERE o.user_id = c.user_id
                        AND o.species_id = s.id
                        AND o.created_at = c.created_at
                    )
                    """);
        } catch (Exception exception) {
            log.debug("Legacy checkins migration skipped: {}", exception.getMessage());
        }
    }
}
