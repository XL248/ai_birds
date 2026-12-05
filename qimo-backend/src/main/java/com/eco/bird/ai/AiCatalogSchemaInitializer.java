package com.eco.bird.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Order(2)
@Component
@RequiredArgsConstructor
public class AiCatalogSchemaInitializer implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final AiCatalogService catalogService;

    @Value("${app.ai.catalog-sync-on-startup:true}")
    private boolean syncOnStartup;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbc.execute("""
                    CREATE TABLE IF NOT EXISTS ai_class_catalog (
                      id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
                      class_index INT NOT NULL,
                      class_name VARCHAR(160) NOT NULL,
                      scientific_name VARCHAR(160) NOT NULL,
                      common_name VARCHAR(160) NOT NULL DEFAULT '',
                      english_name VARCHAR(160) NOT NULL DEFAULT '',
                      order_name VARCHAR(100) NOT NULL DEFAULT '',
                      family_name VARCHAR(100) NOT NULL DEFAULT '',
                      aliases TEXT NULL,
                      matched_species_id INT UNSIGNED NULL,
                      review_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
                      reviewed_at TIMESTAMP NULL,
                      review_note VARCHAR(255) NOT NULL DEFAULT '',
                      synced_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      UNIQUE KEY uk_ai_class_index (class_index),
                      KEY idx_ai_class_scientific (scientific_name),
                      KEY idx_ai_class_match (matched_species_id),
                      KEY idx_ai_class_family (family_name),
                      KEY idx_ai_class_review (review_status),
                      CONSTRAINT fk_ai_class_species FOREIGN KEY (matched_species_id)
                        REFERENCES bird_species(id) ON DELETE SET NULL
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);
            ensureReviewColumns();
            jdbc.update("""
                    UPDATE ai_class_catalog
                    SET review_status = CASE
                      WHEN matched_species_id IS NULL THEN 'PENDING'
                      ELSE 'MATCHED'
                    END
                    WHERE review_status IS NULL OR review_status = ''
                    """);
            log.info("AI class catalog schema is ready");
            if (syncOnStartup) {
                syncCatalogInBackground();
            }
        } catch (Exception exception) {
            log.warn("AI class catalog schema initialization skipped: {}", exception.getMessage());
        }
    }

    /**
     * 侧车可能正由 {@link AiSidecarAutostart} 同时拉起（首次加载模型约 15~25 秒），
     * 因此同步放到后台线程里重试，既不让启动失败一次就放弃，也不阻塞 Spring 启动。
     */
    private void syncCatalogInBackground() {
        Thread worker = new Thread(() -> {
            for (int attempt = 1; attempt <= 20; attempt++) {
                try {
                    log.info("AI class catalog sync completed: {}", catalogService.syncFromSidecar());
                    return;
                } catch (Exception exception) {
                    if (attempt == 20) {
                        log.warn("AI class catalog startup sync skipped: {}", exception.getMessage());
                        return;
                    }
                    try {
                        Thread.sleep(5000L);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }, "ai-catalog-sync");
        worker.setDaemon(true);
        worker.start();
    }

    private void ensureReviewColumns() {
        if (countColumn("ai_class_catalog", "review_status") == 0) {
            jdbc.execute("""
                    ALTER TABLE ai_class_catalog
                    ADD COLUMN review_status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
                    AFTER matched_species_id
                    """);
        }
        if (countColumn("ai_class_catalog", "reviewed_at") == 0) {
            jdbc.execute("""
                    ALTER TABLE ai_class_catalog
                    ADD COLUMN reviewed_at TIMESTAMP NULL
                    AFTER review_status
                    """);
        }
        if (countColumn("ai_class_catalog", "review_note") == 0) {
            jdbc.execute("""
                    ALTER TABLE ai_class_catalog
                    ADD COLUMN review_note VARCHAR(255) NOT NULL DEFAULT ''
                    AFTER reviewed_at
                    """);
        }
        if (countIndex("ai_class_catalog", "idx_ai_class_review") == 0) {
            jdbc.execute("""
                    ALTER TABLE ai_class_catalog
                    ADD INDEX idx_ai_class_review (review_status)
                    """);
        }
        dropLegacyScientificUniqueKey();
    }

    /**
     * 旧版本把 scientific_name 建成了唯一键，重训后同序号换学名或同学名换序号时
     * 同步会因唯一冲突报 500；学名并非天然唯一，降级为普通索引。
     */
    private void dropLegacyScientificUniqueKey() {
        if (countIndex("ai_class_catalog", "uk_ai_class_scientific") == 0) {
            return;
        }
        try {
            jdbc.execute("ALTER TABLE ai_class_catalog DROP INDEX uk_ai_class_scientific");
            log.info("Dropped legacy unique key uk_ai_class_scientific on ai_class_catalog");
        } catch (Exception exception) {
            log.warn("Unable to drop legacy unique key uk_ai_class_scientific: {}",
                    exception.getMessage());
            return;
        }
        if (countIndex("ai_class_catalog", "idx_ai_class_scientific") == 0) {
            try {
                jdbc.execute("""
                        ALTER TABLE ai_class_catalog
                        ADD INDEX idx_ai_class_scientific (scientific_name)
                        """);
            } catch (Exception exception) {
                log.warn("Unable to add index idx_ai_class_scientific: {}",
                        exception.getMessage());
            }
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

    private Integer countIndex(String table, String index) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ?
                  AND INDEX_NAME = ?
                """, Integer.class, table, index);
        return count == null ? 0 : count;
    }
}
