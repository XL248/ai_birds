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
        if (hasSeedData()) {
            log.info("Bird catalog already populated, seed script skipped");
            try {
                ensureObservationColumns();
                migrateLegacyCheckins();
            } catch (Exception exception) {
                log.warn("Bird catalog column check skipped: {}", exception.getMessage());
            }
            return;
        }
        try (Connection connection = dataSource.getConnection()) {
            ClassPathResource full = new ClassPathResource("db/seed/bird_full.sql");
            ClassPathResource seed = full.exists() ? full : new ClassPathResource("bird_catalog.sql");
            log.info("Bird catalog is empty, seeding from {}", seed.getFilename());
            ScriptUtils.executeSqlScript(
                    connection,
                    new EncodedResource(seed, StandardCharsets.UTF_8));
            ensureObservationColumns();
            migrateLegacyCheckins();
            log.info("Bird catalog seeded successfully");
        } catch (Exception exception) {
            log.warn("Bird catalog initialization skipped: {}", exception.getMessage());
        }
    }

    /**
     * 判断物种表是否已有数据。已有数据时不再执行种子脚本，
     * 避免 bird_catalog.sql 的代表物种覆盖全量图鉴。
     *
     * @return 表存在且行数大于 0 时返回 true
     */
    private boolean hasSeedData() {
        try {
            Integer tables = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables "
                            + "WHERE table_schema = DATABASE() AND table_name = 'bird_species'",
                    Integer.class);
            if (tables == null || tables == 0) {
                return false;
            }
            Integer rows = jdbc.queryForObject("SELECT COUNT(*) FROM bird_species", Integer.class);
            return rows != null && rows > 0;
        } catch (Exception exception) {
            log.warn("Bird catalog seed check skipped: {}", exception.getMessage());
            return false;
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
