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
                repairSpeciesImages();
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
            repairSpeciesImages();
            log.info("Bird catalog seeded successfully");
        } catch (Exception exception) {
            log.warn("Bird catalog initialization skipped: {}", exception.getMessage());
        }
    }

    /**
     * 用图集封面回填物种主图。种子数据里有一批 image_url 为空或指向早期扁平目录
     * （/image/0031.jpeg、/image/rj_xx.jpg 等）的图片，与实际物种对不上；
     * 组员已按 slug 建好 public/image/species/&lt;slug&gt;/ 目录并写入 bird_photo，
     * 这里按「封面优先、其次 sort_order」取第一张回填。
     *
     * <p>脚本幂等：修好之后再执行是 0 行受影响，也不会覆盖后台「替换主图」写入的
     * 自定义 URL，因为那些值既不是空值也不匹配脚本里的老路径规则。</p>
     */
    private void repairSpeciesImages() {
        ClassPathResource patch = new ClassPathResource("db/seed/repair_species_images.sql");
        if (!patch.exists()) {
            return;
        }
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(
                    connection,
                    new EncodedResource(patch, StandardCharsets.UTF_8));
            Integer blank = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM bird_species WHERE image_url IS NULL OR image_url = ''",
                    Integer.class);
            if (blank != null && blank > 0) {
                log.warn("Bird catalog still has {} species without a cover image", blank);
            } else {
                log.info("Bird catalog cover images verified, no empty image_url left");
            }
        } catch (Exception exception) {
            log.warn("Bird catalog cover image repair skipped: {}", exception.getMessage());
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
